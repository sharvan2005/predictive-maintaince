import { Bot } from 'lucide-react';

export function ChatLoadingIndicator() {
    return (
        <div className="flex gap-3 justify-start" role="status" aria-live="polite">
            <div
                className="h-8 w-8 rounded-lg bg-secondary border border-border flex items-center justify-center shrink-0 mt-1"
                aria-hidden="true"
            >
                <Bot className="h-4 w-4 text-primary animate-pulse" />
            </div>
            <div className="rounded-xl px-4 py-3 bg-card border border-border shadow-sm flex items-center gap-3 text-sm text-muted-foreground">
                <div className="flex items-center gap-1" aria-hidden="true">
                    <span className="h-2 w-2 rounded-full bg-primary/70 animate-bounce [animation-delay:-0.3s]" />
                    <span className="h-2 w-2 rounded-full bg-primary/70 animate-bounce [animation-delay:-0.15s]" />
                    <span className="h-2 w-2 rounded-full bg-primary/70 animate-bounce" />
                </div>
                <span>Analyzing machine health and maintenance knowledge...</span>
            </div>
        </div>
    );
}
