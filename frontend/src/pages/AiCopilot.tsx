import { useEffect, useRef, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
    AlertTriangle,
    Bot,
    History,
    Plus,
    RefreshCw,
    Server,
    X,
} from 'lucide-react';
import { getMachines } from '../services/api';
import { getAiMachineHealth } from '../services/copilotApi';
import { useCopilot } from '../hooks/useCopilot';
import { ChatMessage } from '../components/copilot/ChatMessage';
import { ChatInput } from '../components/copilot/ChatInput';
import { ConversationHistory } from '../components/copilot/ConversationHistory';
import { SuggestedQuestions } from '../components/copilot/SuggestedQuestions';
import { ChatLoadingIndicator } from '../components/copilot/ChatLoadingIndicator';

export function AiCopilot() {
    const [searchParams, setSearchParams] = useSearchParams();
    const selectedMachineCode = searchParams.get('machineCode');

    const [inputValue, setInputValue] = useState('');
    const [showHistory, setShowHistory] = useState(true);

    const messagesContainerRef = useRef<HTMLDivElement>(null);
    const shouldAutoScrollRef = useRef(true);

    const { data: machines } = useQuery({
        queryKey: ['machines'],
        queryFn: getMachines,
    });

    const { data: machineHealth } = useQuery({
        queryKey: ['aiMachineHealth', selectedMachineCode],
        queryFn: () => getAiMachineHealth(selectedMachineCode!),
        enabled: Boolean(selectedMachineCode),
        retry: false,
    });

    const {
        activeConversationId,
        conversationIds,
        labelsById,
        messages,
        isSending,
        isLoadingConversations,
        isFetchingConversations,
        isLoadingHistoryMessages,
        conversationsError,
        chatError,
        canRetry,
        startNewChat,
        selectConversation,
        removeConversation,
        sendMessage,
        retryLastMessage,
        dismissError,
        refetchConversations,
    } = useCopilot();

    const handleScroll = () => {
        const el = messagesContainerRef.current;
        if (!el) return;
        const distanceFromBottom = el.scrollHeight - el.scrollTop - el.clientHeight;
        shouldAutoScrollRef.current = distanceFromBottom < 100;
    };

    useEffect(() => {
        const el = messagesContainerRef.current;
        if (!el || !shouldAutoScrollRef.current) return;
        el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
    }, [messages, isSending]);

    const handleSend = async () => {
        if (!inputValue.trim() || isSending) return;
        const text = inputValue;
        setInputValue('');
        shouldAutoScrollRef.current = true;
        await sendMessage(text);
    };

    const handleSelectSuggestion = async (question: string) => {
        if (isSending) return;
        shouldAutoScrollRef.current = true;
        await sendMessage(question);
    };

    const clearMachineContext = () => {
        const next = new URLSearchParams(searchParams);
        next.delete('machineCode');
        setSearchParams(next, { replace: true });
    };

    return (
        <div className="flex flex-col h-[calc(100vh-7.5rem)] min-h-[480px] gap-4">
            {/* Header */}
            <div className="flex flex-wrap items-center justify-between gap-3 pb-3 border-b border-border shrink-0">
                <div className="flex items-center gap-3">
                    <div className="h-10 w-10 rounded-xl bg-secondary border border-border flex items-center justify-center shrink-0">
                        <Bot className="h-5 w-5 text-primary" />
                    </div>
                    <div>
                        <div className="flex items-center gap-2.5">
                            <h2 className="text-xl font-bold tracking-tight text-foreground">
                                AI Maintenance Copilot
                            </h2>
                            <span className="text-[11px] font-medium px-2 py-0.5 rounded-full bg-secondary text-muted-foreground border border-border/70">
                                Powered by Gemini
                            </span>
                        </div>
                        <p className="text-xs text-muted-foreground mt-0.5">
                            Machine-health diagnostics, telemetry analysis, and RAG-grounded maintenance guidance
                        </p>
                    </div>
                </div>

                <div className="flex items-center gap-2">
                    <button
                        type="button"
                        onClick={() => void startNewChat()}
                        disabled={isSending}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-secondary text-secondary-foreground text-sm font-medium hover:bg-secondary/80 disabled:opacity-50 transition-colors"
                    >
                        <Plus className="h-4 w-4" />
                        <span>New Chat</span>
                    </button>
                    <button
                        type="button"
                        onClick={() => setShowHistory((prev) => !prev)}
                        aria-expanded={showHistory}
                        className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border text-sm font-medium transition-colors ${
                            showHistory
                                ? 'bg-secondary/80 text-foreground border-border'
                                : 'bg-card text-muted-foreground border-border hover:text-foreground hover:bg-secondary/40'
                        }`}
                    >
                        <History className="h-4 w-4" />
                        <span className="hidden sm:inline">History</span>
                    </button>
                </div>
            </div>

            {/* Machine Context Bar (when navigated from Machine Detail) */}
            {selectedMachineCode && (
                <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-2.5 rounded-xl bg-card border border-border text-xs shrink-0">
                    <div className="flex flex-wrap items-center gap-3">
                        <div className="flex items-center gap-1.5 font-semibold text-foreground">
                            <Server className="h-3.5 w-3.5 text-primary" />
                            <span>Machine Context: {selectedMachineCode}</span>
                        </div>
                        {machineHealth && (
                            <>
                                {machineHealth.status && (
                                    <span className="px-2 py-0.5 rounded bg-secondary text-secondary-foreground font-medium">
                                        {machineHealth.status}
                                    </span>
                                )}
                                {typeof machineHealth.healthScore === 'number' && (
                                    <span className="text-muted-foreground">
                                        Health Score:{' '}
                                        <strong className="text-foreground">
                                            {machineHealth.healthScore.toFixed(1)}/100
                                        </strong>
                                    </span>
                                )}
                                {machineHealth.riskLevel && machineHealth.riskLevel !== 'UNKNOWN' && (
                                    <span className="text-muted-foreground">
                                        Risk:{' '}
                                        <strong className="text-foreground">{machineHealth.riskLevel}</strong>
                                    </span>
                                )}
                            </>
                        )}
                    </div>
                    <button
                        type="button"
                        onClick={clearMachineContext}
                        className="inline-flex items-center gap-1 text-muted-foreground hover:text-foreground transition-colors"
                        aria-label="Clear machine context"
                    >
                        <X className="h-3.5 w-3.5" />
                        <span>Clear</span>
                    </button>
                </div>
            )}

            {/* Main Workspace: History Sidebar + Chat Area */}
            <div className="flex-1 min-h-0 flex gap-4 relative">
                {showHistory && (
                    <aside className="w-64 lg:w-72 shrink-0 hidden md:block h-full">
                        <ConversationHistory
                            conversationIds={conversationIds}
                            activeConversationId={activeConversationId}
                            labelsById={labelsById}
                            isLoading={isLoadingConversations}
                            isFetching={isFetchingConversations}
                            error={conversationsError}
                            onSelectConversation={(id) => void selectConversation(id)}
                            onNewChat={() => void startNewChat()}
                            onRefresh={() => void refetchConversations()}
                            onDeleteConversation={removeConversation}
                        />
                    </aside>
                )}

                {/* Mobile History Drawer */}
                {showHistory && (
                    <div className="md:hidden fixed inset-0 z-40 bg-background/80 backdrop-blur-sm flex">
                        <div className="w-72 max-w-[85vw] h-full p-3 bg-background border-r border-border flex flex-col gap-2">
                            <div className="flex items-center justify-between px-1">
                                <span className="text-sm font-semibold">Conversation History</span>
                                <button
                                    type="button"
                                    onClick={() => setShowHistory(false)}
                                    className="p-1.5 rounded-md text-muted-foreground hover:text-foreground hover:bg-secondary"
                                    aria-label="Close history"
                                >
                                    <X className="h-4 w-4" />
                                </button>
                            </div>
                            <div className="flex-1 min-h-0">
                                <ConversationHistory
                                    conversationIds={conversationIds}
                                    activeConversationId={activeConversationId}
                                    labelsById={labelsById}
                                    isLoading={isLoadingConversations}
                                    isFetching={isFetchingConversations}
                                    error={conversationsError}
                                    onSelectConversation={(id) => {
                                        void selectConversation(id);
                                        setShowHistory(false);
                                    }}
                                    onNewChat={() => {
                                        void startNewChat();
                                        setShowHistory(false);
                                    }}
                                    onRefresh={() => void refetchConversations()}
                                    onDeleteConversation={removeConversation}
                                />
                            </div>
                        </div>
                        <div className="flex-1" onClick={() => setShowHistory(false)} />
                    </div>
                )}

                {/* Chat Panel */}
                <section className="flex-1 min-w-0 flex flex-col rounded-xl border border-border bg-card/40 overflow-hidden">
                    {/* Messages Scroll Area */}
                    <div
                        ref={messagesContainerRef}
                        onScroll={handleScroll}
                        className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-4"
                    >
                        {isLoadingHistoryMessages ? (
                            <div className="space-y-4 max-w-3xl mx-auto">
                                <div className="h-14 w-2/3 ml-auto rounded-xl bg-secondary/40 animate-pulse" />
                                <div className="h-28 w-3/4 rounded-xl bg-secondary/40 animate-pulse" />
                            </div>
                        ) : messages.length === 0 ? (
                            <SuggestedQuestions
                                machines={machines}
                                selectedMachineCode={selectedMachineCode}
                                onSelectQuestion={(q) => void handleSelectSuggestion(q)}
                                disabled={isSending}
                            />
                        ) : (
                            <div className="space-y-4 max-w-4xl mx-auto">
                                {messages.map((msg) => (
                                    <ChatMessage key={msg.id} message={msg} />
                                ))}
                                {isSending && <ChatLoadingIndicator />}
                            </div>
                        )}
                    </div>

                    {/* Error Banner */}
                    {chatError && (
                        <div
                            role="alert"
                            className="mx-4 mb-3 px-4 py-3 rounded-xl bg-destructive/10 border border-destructive/30 text-destructive text-xs flex flex-wrap items-center justify-between gap-3"
                        >
                            <div className="flex items-start gap-2.5 min-w-0">
                                <AlertTriangle className="h-4 w-4 shrink-0 mt-0.5" />
                                <div className="space-y-0.5">
                                    <div className="font-semibold">{chatError.title}</div>
                                    <div className="opacity-90">{chatError.message}</div>
                                    {canRetry && (
                                        <div className="text-[11px] opacity-75">
                                            Note: retrying resends the last prompt to the backend.
                                        </div>
                                    )}
                                </div>
                            </div>
                            <div className="flex items-center gap-2 shrink-0">
                                {canRetry && (
                                    <button
                                        type="button"
                                        onClick={() => void retryLastMessage()}
                                        disabled={isSending}
                                        className="inline-flex items-center gap-1 px-2.5 py-1 rounded-md bg-destructive/20 hover:bg-destructive/30 font-medium transition-colors disabled:opacity-50"
                                    >
                                        <RefreshCw className="h-3.5 w-3.5" />
                                        <span>Retry</span>
                                    </button>
                                )}
                                <button
                                    type="button"
                                    onClick={dismissError}
                                    className="p-1 rounded hover:bg-destructive/20 transition-colors"
                                    aria-label="Dismiss error"
                                >
                                    <X className="h-3.5 w-3.5" />
                                </button>
                            </div>
                        </div>
                    )}

                    {/* Input Area */}
                    <div className="p-3 sm:p-4 border-t border-border bg-background/60 shrink-0">
                        <div className="max-w-4xl mx-auto">
                            <ChatInput
                                value={inputValue}
                                onChange={setInputValue}
                                onSubmit={() => void handleSend()}
                                isSending={isSending}
                                placeholder={
                                    selectedMachineCode
                                        ? `Ask about machine ${selectedMachineCode}, its telemetry, or maintenance actions...`
                                        : undefined
                                }
                            />
                        </div>
                    </div>
                </section>
            </div>
        </div>
    );
}
