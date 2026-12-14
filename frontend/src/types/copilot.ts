export interface ChatRequest {
    conversationId: string;
    message: string;
}

export interface ChatResponse {
    conversationId: string;
    answer: string;
    timestamp: string;
}

export interface ConversationMessage {
    role: 'USER' | 'ASSISTANT' | 'SYSTEM' | 'TOOL' | string;
    content: string;
}

export interface ConversationResponse {
    conversationId: string;
    messageCount: number;
    messages: ConversationMessage[];
}

export interface CreateConversationResponse {
    conversationId: string;
    message: string;
}

export interface ConversationListResponse {
    conversationCount: number;
    conversationIds: string[];
}

export interface DeleteConversationResponse {
    conversationId: string;
    message: string;
}

export interface SensorSummary {
    vibration: number | null;
    temperature: number | null;
    current: number | null;
    waterFlow: number | null;
    timestamp: string | null;
}

export interface MachineHealth {
    machineCode: string;
    healthScore?: number | null;
    failureProbability?: number | null;
    confidence?: number | null;
    faultType?: string | null;
    modelVersion?: string | null;
    timestamp?: string | null;
    status?: string | null;
    riskLevel?: string | null;
    sensorData?: SensorSummary | null;
    message?: string | null;
}

export interface UiChatMessage {
    id: string;
    role: 'USER' | 'ASSISTANT';
    content: string;
    timestamp?: string;
}

export interface CopilotApiError {
    status?: number;
    title: string;
    message: string;
    retryable: boolean;
}

export interface HealthScorePoint {
    timestamp: string;
    healthScore: number;
}

export interface MachineForecastResponse {
    machineCode: string;
    available: boolean;
    status: string;
    reason?: string | null;
    stale: boolean;
    latestHealthScore?: number | null;
    latestObservationTimestamp?: string | null;
    historicalPoints: HealthScorePoint[];
    forecastPoints: HealthScorePoint[];
    horizonMinutes: number;
    predictedHealthScore?: number | null;
    estimatedHealthChange?: number | null;
    trend?: 'IMPROVING' | 'STABLE' | 'DECLINING' | string | null;
    modelName: string;
    sampleCount: number;
    holdoutMae?: number | null;
    historicalStartTimestamp?: string | null;
    historicalEndTimestamp?: string | null;
    generatedAt: string;
}

/**
 * Extension point for future machine-health forecasting integration.
 */
export interface MachineForecastExtension {
    machineCode: string;
    available: boolean;
    forecast?: MachineForecastResponse;
}
