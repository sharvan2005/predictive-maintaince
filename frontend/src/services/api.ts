import axios from 'axios';
import type { Machine, Telemetry, Prediction, Alert, ShapExplanation } from '../types';
import type { MachineForecastResponse } from '../types/copilot';

export const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8081/api/v1';

export const api = axios.create({
    baseURL: API_BASE_URL,
});

export const getMachines = async (): Promise<Machine[]> => {
    const { data } = await api.get('/machines');
    return data;
};

export const getMachine = async (id: string): Promise<Machine> => {
    const { data } = await api.get(`/machines/${id}`);
    return data;
};

export const getLatestTelemetry = async (machineId: string): Promise<Telemetry> => {
    const { data } = await api.get(`/machines/${machineId}/telemetry/latest`);
    return data;
};

export const getTelemetryHistory = async (machineId: string): Promise<{content: Telemetry[]}> => {
    const { data } = await api.get(`/machines/${machineId}/telemetry?size=20&sort=ts,desc`);
    return data;
};

export const getLatestPrediction = async (machineId: string): Promise<Prediction> => {
    const { data } = await api.get(`/machines/${machineId}/predictions/latest`);
    return data;
};

export const getPredictionHistory = async (machineId: string): Promise<{content: Prediction[]}> => {
    const { data } = await api.get(`/machines/${machineId}/predictions?size=20&sort=ts,desc`);
    return data;
};

export const getAlertsForMachine = async (machineId: string): Promise<Alert[]> => {
    const { data } = await api.get(`/machines/${machineId}/alerts`);
    return data;
};

export const getActiveAlerts = async (): Promise<Alert[]> => {
    const { data } = await api.get('/alerts');
    return data.filter((a: Alert) => a.status === 'OPEN' || a.status === 'ACKNOWLEDGED');
};

export const getAllAlerts = async (): Promise<Alert[]> => {
    const { data } = await api.get('/alerts');
    return data;
};

export const acknowledgeAlert = async (alertId: string): Promise<Alert> => {
    const { data } = await api.post(`/alerts/${alertId}/acknowledge`);
    return data;
};

export const resolveAlert = async (alertId: string): Promise<Alert> => {
    const { data } = await api.post(`/alerts/${alertId}/resolve`);
    return data;
};

export const getExplanations = async (machineId: string, predictionId: string): Promise<ShapExplanation[]> => {
    const { data } = await api.get(`/machines/${machineId}/predictions/${predictionId}/explanations`);
    return data;
};

export const getMachineForecast = async (machineCode: string): Promise<MachineForecastResponse> => {
    const { data } = await api.get<MachineForecastResponse>(
        `/machines/${encodeURIComponent(machineCode)}/forecast`,
        { timeout: 15_000 }
    );
    return data;
};
