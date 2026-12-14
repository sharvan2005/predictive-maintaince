import { useRef, type FormEvent, type KeyboardEvent } from 'react';
import { Send } from 'lucide-react';
import { MAX_MESSAGE_LENGTH } from '../../services/copilotApi';

interface ChatInputProps {
    value: string;
    onChange: (value: string) => void;
    onSubmit: () => void;
    isSending: boolean;
    disabled?: boolean;
    placeholder?: string;
}

export function ChatInput({
    value,
    onChange,
    onSubmit,
    isSending,
    disabled = false,
    placeholder = 'Ask about machine health, sensor readings, fault causes, or maintenance procedures...',
}: ChatInputProps) {
    const textareaRef = useRef<HTMLTextAreaElement>(null);

    const trimmedLength = value.trim().length;
    const isTooLong = value.length > MAX_MESSAGE_LENGTH;
    const canSubmit = trimmedLength > 0 && !isTooLong && !isSending && !disabled;

    const handleKeyDown = (e: KeyboardEvent<HTMLTextAreaElement>) => {
        if (e.key === 'Enter' && !e.shiftKey) {
            e.preventDefault();
            if (canSubmit) {
                onSubmit();
            }
        }
    };

    const handleFormSubmit = (e: FormEvent) => {
        e.preventDefault();
        if (canSubmit) {
            onSubmit();
        }
    };

    const handleInput = (nextValue: string) => {
        onChange(nextValue);
        if (textareaRef.current) {
            textareaRef.current.style.height = 'auto';
            textareaRef.current.style.height = `${Math.min(textareaRef.current.scrollHeight, 160)}px`;
        }
    };

    return (
        <form onSubmit={handleFormSubmit} className="space-y-2">
            <div className="flex items-end gap-2 rounded-xl border border-border bg-card p-2 focus-within:ring-1 focus-within:ring-ring transition-shadow">
                <textarea
                    ref={textareaRef}
                    value={value}
                    onChange={(e) => handleInput(e.target.value)}
                    onKeyDown={handleKeyDown}
                    rows={1}
                    disabled={disabled || isSending}
                    placeholder={placeholder}
                    aria-label="Message AI Maintenance Copilot"
                    className="flex-1 resize-none bg-transparent px-2 py-1.5 text-sm text-foreground placeholder:text-muted-foreground focus:outline-none disabled:opacity-50 max-h-40"
                />
                <button
                    type="submit"
                    disabled={!canSubmit}
                    aria-label="Send message"
                    className="inline-flex items-center justify-center gap-1.5 rounded-lg bg-primary px-3.5 py-2 text-sm font-medium text-primary-foreground hover:bg-primary/90 disabled:opacity-40 disabled:cursor-not-allowed transition-colors shrink-0"
                >
                    <Send className="h-4 w-4" />
                    <span className="hidden sm:inline">Send</span>
                </button>
            </div>

            <div className="flex items-center justify-between px-1 text-xs text-muted-foreground">
                <span>Press Enter to send, Shift+Enter for a new line</span>
                {(value.length > 8000 || isTooLong) && (
                    <span className={isTooLong ? 'text-destructive font-medium' : ''}>
                        {value.length.toLocaleString()} / {MAX_MESSAGE_LENGTH.toLocaleString()} characters
                    </span>
                )}
            </div>
        </form>
    );
}
