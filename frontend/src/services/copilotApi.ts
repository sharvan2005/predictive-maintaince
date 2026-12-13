import axios from 'axios';
import { api } from './api';
import type {
    ChatRequest,
    ChatResponse,
    ConversationListResponse,
    ConversationResponse,
    CopilotApiError,
    CreateConversationResponse,
    DeleteConversationResponse,
    MachineHealth,
} from '../types/copilot';

export const MAX_MESSAGE_LENGTH = 10_000;
export const MAX_CONVERSATION_ID_LENGTH = 36;
const AI_CHAT_TIMEOUT_MS = 60_000;
const AI_DEFAULT_TIMEOUT_MS = 15_000;

interface SpringProblemDetail {
    title?: string;
    detail?: string;
    status?: number;
    message?: string;
}

export function parseCopilotError(error: unknown): CopilotApiError {
    if (axios.isAxiosError(error)) {
        if (error.code === 'ECONNABORTED' || error.message.toLowerCase().includes('timeout')) {
            return {
                title: 'Request Timed Out',
                message: 'The AI copilot took too long to respond. Please try again.',
                retryable: true,
            };
        }

        if (!error.response) {
            return {
                title: 'Network Error',
                message: 'Unable to reach the backend server. Please verify the backend is running.',
                retryable: true,
            };
        }

        const status = error.response.status;
        const data = error.response.data as SpringProblemDetail | undefined;
        const detail = typeof data?.detail === 'string' && data.detail.trim()
            ? data.detail
            : typeof data?.message === 'string' && data.message.trim()
                ? data.message
                : undefined;

        switch (status) {
            case 400:
                return {
                    status,
                    title: data?.title || 'Invalid Request',
                    message: detail || 'The request was invalid. Please check your message and try again.',
                    retryable: false,
                };
            case 401:
                return {
                    status,
                    title: data?.title || 'Authentication / Gemini Key Error',
                    message: detail || 'Authentication failed or the Gemini API key was rejected.',
                    retryable: false,
                };
            case 403:
                return {
                    status,
                    title: data?.title || 'Access Denied',
                    message: detail || 'You do not have permission to perform this action.',
                    retryable: false,
                };
            case 404:
                return {
                    status,
                    title: data?.title || 'Not Found',
                    message: detail || 'The requested conversation or resource could not be found.',
                    retryable: false,
                };
            case 429:
                return {
                    status,
                    title: data?.title || 'Rate Limit Exceeded',
                    message: detail || 'Gemini API quota or rate limit exceeded. Please wait a moment before retrying.',
                    retryable: true,
                };
            case 500:
                return {
                    status,
                    title: data?.title || 'Internal Server Error',
                    message: 'The server encountered an unexpected error while processing your request.',
                    retryable: true,
                };
            case 502:
                return {
                    status,
                    title: data?.title || 'AI Provider Unavailable',
                    message: detail || 'Communication with the Gemini AI service failed. Please try again shortly.',
                    retryable: true,
                };
            case 503:
                return {
                    status,
                    title: data?.title || 'Service Unavailable',
                    message: 'The AI copilot service is temporarily unavailable. Please try again shortly.',
                    retryable: true,
                };
            default:
                return {
                    status,
                    title: data?.title || `Request Failed (${status})`,
                    message: detail || 'An unexpected error occurred while communicating with the AI copilot.',
                    retryable: status >= 500,
                };
        }
    }

    if (error instanceof Error) {
        return {
            title: 'Unexpected Error',
            message: error.message || 'An unexpected error occurred.',
            retryable: false,
        };
    }

    return {
        title: 'Unexpected Error',
        message: 'An unexpected error occurred.',
        retryable: false,
    };
}

export const createConversation = async (): Promise<CreateConversationResponse> => {
    const { data } = await api.post<CreateConversationResponse>(
        '/ai/conversations',
        undefined,
        { timeout: AI_DEFAULT_TIMEOUT_MS }
    );
    if (!data || typeof data.conversationId !== 'string' || !data.conversationId.trim()) {
        throw new Error('Malformed response when creating conversation.');
    }
    return data;
};

export const listConversations = async (): Promise<ConversationListResponse> => {
    const { data } = await api.get<ConversationListResponse>('/ai/conversations', {
        timeout: AI_DEFAULT_TIMEOUT_MS,
    });
    if (!data || !Array.isArray(data.conversationIds)) {
        throw new Error('Malformed conversation list response.');
    }
    return data;
};

export const getConversation = async (conversationId: string): Promise<ConversationResponse> => {
    const { data } = await api.get<ConversationResponse>(
        `/ai/conversations/${encodeURIComponent(conversationId)}`,
        { timeout: AI_DEFAULT_TIMEOUT_MS }
    );
    if (!data || typeof data.conversationId !== 'string' || !Array.isArray(data.messages)) {
        throw new Error('Malformed conversation history response.');
    }
    return data;
};

export const deleteConversation = async (conversationId: string): Promise<DeleteConversationResponse> => {
    const { data } = await api.delete<DeleteConversationResponse>(
        `/ai/conversations/${encodeURIComponent(conversationId)}`,
        { timeout: AI_DEFAULT_TIMEOUT_MS }
    );
    return data;
};

export const sendChatMessage = async (payload: ChatRequest): Promise<ChatResponse> => {
    const trimmedMessage = payload.message.trim();
    if (!trimmedMessage) {
        throw new Error('Message cannot be empty.');
    }
    if (trimmedMessage.length > MAX_MESSAGE_LENGTH) {
        throw new Error(`Message cannot exceed ${MAX_MESSAGE_LENGTH} characters.`);
    }
    if (!payload.conversationId || payload.conversationId.length > MAX_CONVERSATION_ID_LENGTH) {
        throw new Error(`Conversation ID must be between 1 and ${MAX_CONVERSATION_ID_LENGTH} characters.`);
    }

    const { data } = await api.post<ChatResponse>(
        '/ai/chat',
        {
            conversationId: payload.conversationId,
            message: trimmedMessage,
        },
        { timeout: AI_CHAT_TIMEOUT_MS }
    );

    if (!data || typeof data.answer !== 'string' || !data.answer.trim()) {
        throw new Error('Received an empty or malformed response from the AI copilot.');
    }

    return data;
};

export const getAiMachineHealth = async (machineCode: string): Promise<MachineHealth> => {
    const { data } = await api.get<MachineHealth>(
        `/ai/health/${encodeURIComponent(machineCode)}`,
        { timeout: AI_DEFAULT_TIMEOUT_MS }
    );
    if (!data || typeof data.machineCode !== 'string') {
        throw new Error('Malformed machine health response.');
    }
    return data;
};
