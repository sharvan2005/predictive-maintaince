import { useState } from 'react';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import { Bot, Check, Copy, User } from 'lucide-react';
import type { UiChatMessage } from '../../types/copilot';

interface ChatMessageProps {
    message: UiChatMessage;
}

export function ChatMessage({ message }: ChatMessageProps) {
    const [copied, setCopied] = useState(false);
    const isUser = message.role === 'USER';

    const handleCopy = async () => {
        try {
            await navigator.clipboard.writeText(message.content);
            setCopied(true);
            setTimeout(() => setCopied(false), 2000);
        } catch {
            // Clipboard API may be unavailable in insecure contexts
        }
    };

    return (
        <div
            className={`flex gap-3 ${isUser ? 'justify-end' : 'justify-start'}`}
            data-testid={`chat-message-${message.role.toLowerCase()}`}
        >
            {!isUser && (
                <div
                    className="h-8 w-8 rounded-lg bg-secondary border border-border flex items-center justify-center shrink-0 mt-1"
                    aria-hidden="true"
                >
                    <Bot className="h-4 w-4 text-primary" />
                </div>
            )}

            <div
                className={`group relative max-w-[88%] sm:max-w-[78%] rounded-xl px-4 py-3 text-sm leading-relaxed ${
                    isUser
                        ? 'bg-secondary text-secondary-foreground border border-border'
                        : 'bg-card text-card-foreground border border-border shadow-sm'
                }`}
            >
                {isUser ? (
                    <p className="whitespace-pre-wrap break-words">{message.content}</p>
                ) : (
                    <div className="space-y-2 break-words">
                        <ReactMarkdown
                            remarkPlugins={[remarkGfm]}
                            components={{
                                h1: ({ children }) => (
                                    <h1 className="text-lg font-bold text-foreground mt-3 mb-1.5 first:mt-0">
                                        {children}
                                    </h1>
                                ),
                                h2: ({ children }) => (
                                    <h2 className="text-base font-semibold text-foreground mt-3 mb-1.5 first:mt-0">
                                        {children}
                                    </h2>
                                ),
                                h3: ({ children }) => (
                                    <h3 className="text-sm font-semibold text-foreground mt-2.5 mb-1 first:mt-0">
                                        {children}
                                    </h3>
                                ),
                                p: ({ children }) => (
                                    <p className="text-sm text-foreground/95 leading-relaxed mb-2 last:mb-0">
                                        {children}
                                    </p>
                                ),
                                ul: ({ children }) => (
                                    <ul className="list-disc pl-5 space-y-1 my-2 text-foreground/95">
                                        {children}
                                    </ul>
                                ),
                                ol: ({ children }) => (
                                    <ol className="list-decimal pl-5 space-y-1 my-2 text-foreground/95">
                                        {children}
                                    </ol>
                                ),
                                li: ({ children }) => <li className="leading-relaxed">{children}</li>,
                                strong: ({ children }) => (
                                    <strong className="font-semibold text-foreground">{children}</strong>
                                ),
                                blockquote: ({ children }) => (
                                    <blockquote className="border-l-2 border-primary/50 pl-3 py-0.5 my-2 text-muted-foreground italic">
                                        {children}
                                    </blockquote>
                                ),
                                code: ({ className, children, ...props }) => {
                                    const isBlock = Boolean(className);
                                    if (isBlock) {
                                        return (
                                            <code
                                                className={`block font-mono text-xs text-foreground ${className ?? ''}`}
                                                {...props}
                                            >
                                                {children}
                                            </code>
                                        );
                                    }
                                    return (
                                        <code
                                            className="px-1.5 py-0.5 rounded bg-secondary text-foreground font-mono text-xs"
                                            {...props}
                                        >
                                            {children}
                                        </code>
                                    );
                                },
                                pre: ({ children }) => (
                                    <pre className="my-2 p-3 rounded-lg bg-secondary/70 border border-border overflow-x-auto text-xs">
                                        {children}
                                    </pre>
                                ),
                                table: ({ children }) => (
                                    <div className="my-3 w-full overflow-x-auto rounded-lg border border-border">
                                        <table className="w-full text-xs text-left border-collapse">
                                            {children}
                                        </table>
                                    </div>
                                ),
                                thead: ({ children }) => (
                                    <thead className="bg-secondary/60 text-muted-foreground border-b border-border">
                                        {children}
                                    </thead>
                                ),
                                th: ({ children }) => (
                                    <th className="px-3 py-2 font-semibold whitespace-nowrap">{children}</th>
                                ),
                                td: ({ children }) => (
                                    <td className="px-3 py-2 border-t border-border/60 align-top">
                                        {children}
                                    </td>
                                ),
                                hr: () => <hr className="my-3 border-border/70" />,
                                a: ({ href, children }) => (
                                    <a
                                        href={href}
                                        target="_blank"
                                        rel="noopener noreferrer"
                                        className="text-blue-400 underline hover:text-blue-300"
                                    >
                                        {children}
                                    </a>
                                ),
                            }}
                        >
                            {message.content}
                        </ReactMarkdown>

                        <div className="pt-2 mt-2 border-t border-border/50 flex items-center justify-between gap-2">
                            <span className="text-[11px] text-muted-foreground">
                                Decision support only — verify recommendations before performing maintenance.
                            </span>
                            <button
                                type="button"
                                onClick={handleCopy}
                                className="inline-flex items-center gap-1 px-2 py-1 rounded text-xs text-muted-foreground hover:text-foreground hover:bg-secondary/70 transition-colors shrink-0"
                                aria-label="Copy response"
                                title="Copy response"
                            >
                                {copied ? (
                                    <>
                                        <Check className="h-3.5 w-3.5 text-green-500" />
                                        <span className="text-green-500">Copied</span>
                                    </>
                                ) : (
                                    <>
                                        <Copy className="h-3.5 w-3.5" />
                                        <span>Copy</span>
                                    </>
                                )}
                            </button>
                        </div>
                    </div>
                )}
            </div>

            {isUser && (
                <div
                    className="h-8 w-8 rounded-lg bg-secondary/70 border border-border flex items-center justify-center shrink-0 mt-1"
                    aria-hidden="true"
                >
                    <User className="h-4 w-4 text-muted-foreground" />
                </div>
            )}
        </div>
    );
}
