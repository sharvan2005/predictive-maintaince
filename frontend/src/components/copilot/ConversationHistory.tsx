import { useState } from 'react';
import { MessageSquare, Plus, RefreshCw, Trash2, AlertCircle, Check, X } from 'lucide-react';
import type { CopilotApiError } from '../../types/copilot';

interface ConversationHistoryProps {
    conversationIds: string[];
    activeConversationId: string | null;
    labelsById: Record<string, string>;
    isLoading: boolean;
    isFetching: boolean;
    error: CopilotApiError | null;
    onSelectConversation: (conversationId: string) => void;
    onNewChat: () => void;
    onRefresh: () => void;
    onDeleteConversation: (conversationId: string) => Promise<void>;
}

export function ConversationHistory({
    conversationIds,
    activeConversationId,
    labelsById,
    isLoading,
    isFetching,
    error,
    onSelectConversation,
    onNewChat,
    onRefresh,
    onDeleteConversation,
}: ConversationHistoryProps) {
    const [confirmingDeleteId, setConfirmingDeleteId] = useState<string | null>(null);
    const [deletingId, setDeletingId] = useState<string | null>(null);

    const handleConfirmDelete = async (id: string) => {
        setDeletingId(id);
        try {
            await onDeleteConversation(id);
            setConfirmingDeleteId(null);
        } finally {
            setDeletingId(null);
        }
    };

    const formatFallbackLabel = (id: string) => {
        const short = id.length > 8 ? id.slice(0, 8) : id;
        return `Conversation ${short}`;
    };

    return (
        <div className="flex flex-col h-full bg-card border border-border rounded-xl overflow-hidden">
            <div className="p-3 border-b border-border flex items-center justify-between gap-2">
                <span className="text-sm font-semibold text-foreground">Conversations</span>
                <div className="flex items-center gap-1">
                    <button
                        type="button"
                        onClick={onRefresh}
                        disabled={isFetching}
                        className="p-1.5 rounded-md text-muted-foreground hover:text-foreground hover:bg-secondary/60 disabled:opacity-50 transition-colors"
                        title="Refresh conversations"
                        aria-label="Refresh conversations"
                    >
                        <RefreshCw className={`h-4 w-4 ${isFetching ? 'animate-spin' : ''}`} />
                    </button>
                    <button
                        type="button"
                        onClick={onNewChat}
                        className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-md bg-secondary text-secondary-foreground text-xs font-medium hover:bg-secondary/80 transition-colors"
                    >
                        <Plus className="h-3.5 w-3.5" />
                        <span>New</span>
                    </button>
                </div>
            </div>

            <div className="flex-1 overflow-y-auto p-2 space-y-1">
                {isLoading ? (
                    <div className="p-4 space-y-2">
                        <div className="h-9 rounded-lg bg-secondary/50 animate-pulse" />
                        <div className="h-9 rounded-lg bg-secondary/50 animate-pulse" />
                        <div className="h-9 rounded-lg bg-secondary/50 animate-pulse" />
                    </div>
                ) : error ? (
                    <div className="p-3 rounded-lg bg-destructive/10 border border-destructive/20 text-xs text-destructive space-y-2">
                        <div className="flex items-center gap-1.5 font-semibold">
                            <AlertCircle className="h-4 w-4 shrink-0" />
                            <span>{error.title}</span>
                        </div>
                        <p className="opacity-90">{error.message}</p>
                        <button
                            type="button"
                            onClick={onRefresh}
                            className="underline font-medium hover:opacity-80"
                        >
                            Retry
                        </button>
                    </div>
                ) : conversationIds.length === 0 ? (
                    <div className="p-6 text-center text-xs text-muted-foreground">
                        No saved conversations yet. Send a message to start a persistent conversation.
                    </div>
                ) : (
                    conversationIds.map((id) => {
                        const isActive = id === activeConversationId;
                        const isConfirming = confirmingDeleteId === id;
                        const isDeleting = deletingId === id;
                        const label = labelsById[id] || formatFallbackLabel(id);

                        return (
                            <div
                                key={id}
                                className={`group flex items-center justify-between gap-1 rounded-lg px-2.5 py-2 text-sm transition-colors ${
                                    isActive
                                        ? 'bg-secondary text-secondary-foreground'
                                        : 'text-muted-foreground hover:bg-secondary/50 hover:text-foreground'
                                }`}
                            >
                                <button
                                    type="button"
                                    onClick={() => onSelectConversation(id)}
                                    className="flex items-center gap-2 min-w-0 flex-1 text-left"
                                    title={label}
                                >
                                    <MessageSquare className="h-3.5 w-3.5 shrink-0 opacity-75" />
                                    <span className="truncate text-xs font-medium">{label}</span>
                                </button>

                                {isConfirming ? (
                                    <div className="flex items-center gap-1 shrink-0">
                                        <button
                                            type="button"
                                            disabled={isDeleting}
                                            onClick={() => void handleConfirmDelete(id)}
                                            className="p-1 rounded text-destructive hover:bg-destructive/20 disabled:opacity-50"
                                            title="Confirm delete"
                                            aria-label="Confirm delete conversation"
                                        >
                                            <Check className="h-3.5 w-3.5" />
                                        </button>
                                        <button
                                            type="button"
                                            disabled={isDeleting}
                                            onClick={() => setConfirmingDeleteId(null)}
                                            className="p-1 rounded text-muted-foreground hover:bg-secondary"
                                            title="Cancel delete"
                                            aria-label="Cancel delete conversation"
                                        >
                                            <X className="h-3.5 w-3.5" />
                                        </button>
                                    </div>
                                ) : (
                                    <button
                                        type="button"
                                        onClick={() => setConfirmingDeleteId(id)}
                                        className="p-1 rounded opacity-0 group-hover:opacity-100 focus:opacity-100 text-muted-foreground hover:text-destructive hover:bg-destructive/10 transition-all shrink-0"
                                        title="Delete conversation"
                                        aria-label="Delete conversation"
                                    >
                                        <Trash2 className="h-3.5 w-3.5" />
                                    </button>
                                )}
                            </div>
                        );
                    })
                )}
            </div>

            <div className="p-2.5 border-t border-border/60 text-[11px] text-muted-foreground">
                Memory retains up to 20 recent messages per conversation.
            </div>
        </div>
    );
}
