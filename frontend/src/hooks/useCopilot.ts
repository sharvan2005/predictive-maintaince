import { useCallback, useEffect, useRef, useState } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import {
    createConversation,
    deleteConversation,
    getConversation,
    listConversations,
    parseCopilotError,
    sendChatMessage,
} from '../services/copilotApi';
import type {
    ConversationMessage,
    CopilotApiError,
    UiChatMessage,
} from '../types/copilot';

const ACTIVE_CONVERSATION_STORAGE_KEY = 'pm_copilot_active_conversation_id';

function filterUserVisibleMessages(messages: ConversationMessage[], conversationId: string): UiChatMessage[] {
    return messages
        .filter((msg) => msg.role === 'USER' || msg.role === 'ASSISTANT')
        .map((msg, idx) => ({
            id: `${conversationId}-${idx}-${msg.role}`,
            role: msg.role as 'USER' | 'ASSISTANT',
            content: msg.content,
        }));
}

function deriveConversationLabel(messages: UiChatMessage[]): string | undefined {
    const firstUserMsg = messages.find((m) => m.role === 'USER' && m.content.trim().length > 0);
    if (!firstUserMsg) return undefined;
    const clean = firstUserMsg.content.trim().replace(/\s+/g, ' ');
    return clean.length > 48 ? `${clean.slice(0, 48)}...` : clean;
}

export function useCopilot() {
    const queryClient = useQueryClient();

    const [activeConversationId, setActiveConversationId] = useState<string | null>(() => {
        try {
            return localStorage.getItem(ACTIVE_CONVERSATION_STORAGE_KEY);
        } catch {
            return null;
        }
    });

    const [messages, setMessages] = useState<UiChatMessage[]>([]);
    const [isSending, setIsSending] = useState(false);
    const [isLoadingHistoryMessages, setIsLoadingHistoryMessages] = useState(false);
    const [chatError, setChatError] = useState<CopilotApiError | null>(null);
    const [lastFailedPrompt, setLastFailedPrompt] = useState<{
        conversationId: string;
        message: string;
    } | null>(null);
    const [labelsById, setLabelsById] = useState<Record<string, string>>({});

    // Track current active conversation in a ref to prevent stale async responses
    // from appending to a different conversation after switching.
    const activeConversationIdRef = useRef<string | null>(activeConversationId);
    useEffect(() => {
        activeConversationIdRef.current = activeConversationId;
        try {
            if (activeConversationId) {
                localStorage.setItem(ACTIVE_CONVERSATION_STORAGE_KEY, activeConversationId);
            } else {
                localStorage.removeItem(ACTIVE_CONVERSATION_STORAGE_KEY);
            }
        } catch {
            // Ignore localStorage quota/access errors
        }
    }, [activeConversationId]);

    const {
        data: conversationListData,
        isLoading: isLoadingConversations,
        isFetching: isFetchingConversations,
        error: conversationsQueryError,
        refetch: refetchConversations,
    } = useQuery({
        queryKey: ['copilot-conversations'],
        queryFn: listConversations,
    });

    const conversationsError = conversationsQueryError
        ? parseCopilotError(conversationsQueryError)
        : null;

    const loadConversationMessages = useCallback(async (conversationId: string) => {
        setIsLoadingHistoryMessages(true);
        setChatError(null);
        setLastFailedPrompt(null);

        try {
            const response = await getConversation(conversationId);
            if (activeConversationIdRef.current !== conversationId) return;

            const uiMessages = filterUserVisibleMessages(response.messages, conversationId);
            setMessages(uiMessages);

            const label = deriveConversationLabel(uiMessages);
            if (label) {
                setLabelsById((prev) => ({ ...prev, [conversationId]: label }));
            }
        } catch (err) {
            if (activeConversationIdRef.current !== conversationId) return;
            const parsed = parseCopilotError(err);

            // A newly generated conversation ID is not persisted in PostgreSQL
            // until the first message is sent, so 404 is expected for unsent chats.
            if (parsed.status === 404) {
                setMessages([]);
            } else {
                setChatError(parsed);
            }
        } finally {
            if (activeConversationIdRef.current === conversationId) {
                setIsLoadingHistoryMessages(false);
            }
        }
    }, []);

    // Load initial active conversation from localStorage on mount
    const initialLoadDoneRef = useRef(false);
    useEffect(() => {
        if (initialLoadDoneRef.current) return;
        initialLoadDoneRef.current = true;
        if (!activeConversationId) return;

        let cancelled = false;
        getConversation(activeConversationId)
            .then((response) => {
                if (cancelled || activeConversationIdRef.current !== activeConversationId) return;
                const uiMessages = filterUserVisibleMessages(response.messages, activeConversationId);
                setMessages(uiMessages);
                const label = deriveConversationLabel(uiMessages);
                if (label) {
                    setLabelsById((prev) => ({ ...prev, [activeConversationId]: label }));
                }
            })
            .catch((err) => {
                if (cancelled || activeConversationIdRef.current !== activeConversationId) return;
                const parsed = parseCopilotError(err);
                if (parsed.status === 404) {
                    setMessages([]);
                } else {
                    setChatError(parsed);
                }
            });

        return () => {
            cancelled = true;
        };
    }, [activeConversationId]);

    const startNewChat = useCallback(async () => {
        setChatError(null);
        setLastFailedPrompt(null);
        setMessages([]);
        setIsLoadingHistoryMessages(false);

        try {
            const created = await createConversation();
            setActiveConversationId(created.conversationId);
            activeConversationIdRef.current = created.conversationId;
        } catch (err) {
            setActiveConversationId(null);
            activeConversationIdRef.current = null;
            setChatError(parseCopilotError(err));
        }
    }, []);

    const selectConversation = useCallback(
        async (conversationId: string) => {
            if (conversationId === activeConversationIdRef.current && messages.length > 0) {
                return;
            }
            setActiveConversationId(conversationId);
            activeConversationIdRef.current = conversationId;
            await loadConversationMessages(conversationId);
        },
        [loadConversationMessages, messages.length]
    );

    const removeConversation = useCallback(
        async (conversationId: string) => {
            try {
                await deleteConversation(conversationId);
                setLabelsById((prev) => {
                    const next = { ...prev };
                    delete next[conversationId];
                    return next;
                });

                if (activeConversationIdRef.current === conversationId) {
                    setActiveConversationId(null);
                    activeConversationIdRef.current = null;
                    setMessages([]);
                    setChatError(null);
                    setLastFailedPrompt(null);
                }

                await queryClient.invalidateQueries({ queryKey: ['copilot-conversations'] });
            } catch (err) {
                setChatError(parseCopilotError(err));
                throw err;
            }
        },
        [queryClient]
    );

    const executeSend = useCallback(
        async (text: string, isRetry: boolean) => {
            const trimmed = text.trim();
            if (!trimmed || isSending) return;

            setChatError(null);
            setIsSending(true);

            let targetConversationId = activeConversationIdRef.current;

            try {
                if (!targetConversationId) {
                    const created = await createConversation();
                    targetConversationId = created.conversationId;
                    setActiveConversationId(targetConversationId);
                    activeConversationIdRef.current = targetConversationId;
                }

                if (!isRetry) {
                    const userMessage: UiChatMessage = {
                        id: `user-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
                        role: 'USER',
                        content: trimmed,
                        timestamp: new Date().toISOString(),
                    };

                    setMessages((prev) => {
                        const updated = [...prev, userMessage];
                        const label = deriveConversationLabel(updated);
                        if (label && targetConversationId) {
                            setLabelsById((prevLabels) =>
                                prevLabels[targetConversationId!]
                                    ? prevLabels
                                    : { ...prevLabels, [targetConversationId!]: label }
                            );
                        }
                        return updated;
                    });
                }

                const response = await sendChatMessage({
                    conversationId: targetConversationId,
                    message: trimmed,
                });

                void queryClient.invalidateQueries({ queryKey: ['copilot-conversations'] });

                // Guard against appending to the wrong conversation if user switched mid-flight
                if (activeConversationIdRef.current !== targetConversationId) {
                    return;
                }

                setLastFailedPrompt(null);

                const assistantMessage: UiChatMessage = {
                    id: `assistant-${Date.now()}-${Math.random().toString(36).slice(2, 7)}`,
                    role: 'ASSISTANT',
                    content: response.answer,
                    timestamp: response.timestamp,
                };

                setMessages((prev) => [...prev, assistantMessage]);
            } catch (err) {
                const parsed = parseCopilotError(err);
                if (activeConversationIdRef.current === targetConversationId || !targetConversationId) {
                    setChatError(parsed);
                    if (targetConversationId) {
                        setLastFailedPrompt({
                            conversationId: targetConversationId,
                            message: trimmed,
                        });
                    }
                }
            } finally {
                setIsSending(false);
            }
        },
        [isSending, queryClient]
    );

    const sendMessage = useCallback(
        async (text: string) => {
            await executeSend(text, false);
        },
        [executeSend]
    );

    const retryLastMessage = useCallback(async () => {
        if (!lastFailedPrompt || isSending) return;
        if (activeConversationIdRef.current !== lastFailedPrompt.conversationId) {
            setActiveConversationId(lastFailedPrompt.conversationId);
            activeConversationIdRef.current = lastFailedPrompt.conversationId;
        }
        await executeSend(lastFailedPrompt.message, true);
    }, [executeSend, isSending, lastFailedPrompt]);

    const dismissError = useCallback(() => {
        setChatError(null);
    }, []);

    return {
        activeConversationId,
        conversationIds: conversationListData?.conversationIds ?? [],
        conversationCount: conversationListData?.conversationCount ?? 0,
        labelsById,
        messages,
        isSending,
        isLoadingConversations,
        isFetchingConversations,
        isLoadingHistoryMessages,
        conversationsError,
        chatError,
        canRetry: Boolean(lastFailedPrompt && chatError?.retryable),
        hasLastFailedPrompt: Boolean(lastFailedPrompt),
        startNewChat,
        selectConversation,
        removeConversation,
        sendMessage,
        retryLastMessage,
        dismissError,
        refetchConversations,
    };
}
