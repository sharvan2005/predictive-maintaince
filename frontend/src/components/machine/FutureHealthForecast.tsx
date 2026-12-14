import { useQuery } from '@tanstack/react-query';
import { TrendingDown, TrendingUp, Minus, AlertCircle, Clock } from 'lucide-react';
import {
    CartesianGrid,
    Legend,
    Line,
    LineChart,
    ResponsiveContainer,
    Tooltip as RechartsTooltip,
    XAxis,
    YAxis,
} from 'recharts';
import { getMachineForecast } from '../../services/api';

interface ChartPoint {
    timestamp: string;
    observedHealth?: number;
    forecastHealth?: number;
}

export function FutureHealthForecast({ machineCode }: { machineCode: string }) {
    const {
        data: forecast,
        isLoading,
        isError,
    } = useQuery({
        queryKey: ['machineForecast', machineCode],
        queryFn: () => getMachineForecast(machineCode),
        enabled: Boolean(machineCode),
        refetchInterval: 30_000,
        retry: 1,
    });

    if (isLoading) {
        return (
            <div className="border rounded-xl bg-card p-6 shadow-sm mt-6">
                <div className="h-6 w-48 bg-secondary/50 rounded animate-pulse mb-4" />
                <div className="h-64 bg-secondary/30 rounded-lg animate-pulse" />
            </div>
        );
    }

    if (isError || !forecast) {
        return (
            <div className="border rounded-xl bg-card p-6 shadow-sm mt-6">
                <h3 className="font-semibold text-lg mb-2">Future Health Forecast</h3>
                <div className="flex items-center gap-2 text-sm text-destructive bg-destructive/10 border border-destructive/20 rounded-lg p-4">
                    <AlertCircle className="h-4 w-4 shrink-0" />
                    <span>Unable to load future health forecast. Verify the backend and ML service are running.</span>
                </div>
            </div>
        );
    }

    if (!forecast.available) {
        return (
            <div className="border rounded-xl bg-card p-6 shadow-sm mt-6">
                <div className="flex items-center justify-between gap-2 mb-3">
                    <h3 className="font-semibold text-lg">Future Health Forecast</h3>
                    <span className="px-2.5 py-0.5 rounded-full text-xs font-semibold bg-secondary text-muted-foreground">
                        {forecast.status}
                    </span>
                </div>
                <div className="p-4 rounded-lg border border-dashed text-sm text-muted-foreground space-y-1">
                    <p>{forecast.reason || 'Insufficient historical data to generate a forecast.'}</p>
                    <p className="text-xs opacity-80">
                        Available valid samples: {forecast.sampleCount}
                    </p>
                </div>
            </div>
        );
    }

    const chartData: ChartPoint[] = forecast.historicalPoints.map((pt, idx) => {
        const isLastObserved = idx === forecast.historicalPoints.length - 1;
        return {
            timestamp: pt.timestamp,
            observedHealth: pt.healthScore,
            // Bridge the last observed point so the dashed forecast line connects visually
            forecastHealth: isLastObserved ? pt.healthScore : undefined,
        };
    });

    for (const pt of forecast.forecastPoints) {
        chartData.push({
            timestamp: pt.timestamp,
            forecastHealth: pt.healthScore,
        });
    }

    const trend = forecast.trend ?? 'STABLE';
    const change = forecast.estimatedHealthChange ?? 0;
    const changeFormatted = `${change >= 0 ? '+' : ''}${change.toFixed(2)}`;

    const trendBadgeClass =
        trend === 'IMPROVING'
            ? 'bg-green-500/20 text-green-500'
            : trend === 'DECLINING'
              ? 'bg-destructive/20 text-destructive'
              : 'bg-blue-500/20 text-blue-400';

    const TrendIcon =
        trend === 'IMPROVING' ? TrendingUp : trend === 'DECLINING' ? TrendingDown : Minus;

    return (
        <div className="border rounded-xl bg-card p-6 shadow-sm mt-6 space-y-5">
            <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                    <div className="flex items-center gap-2.5">
                        <h3 className="font-semibold text-lg">Future Health Forecast</h3>
                        <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-xs font-semibold ${trendBadgeClass}`}>
                            <TrendIcon className="h-3.5 w-3.5" />
                            {trend}
                        </span>
                        {forecast.stale && (
                            <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-xs font-medium bg-yellow-500/20 text-yellow-500">
                                <Clock className="h-3 w-3" />
                                Historical
                            </span>
                        )}
                    </div>
                    <p className="text-xs text-muted-foreground mt-1">
                        {forecast.modelName} • {forecast.sampleCount} historical samples
                        {typeof forecast.holdoutMae === 'number' && ` • Holdout MAE: ${forecast.holdoutMae.toFixed(2)}`}
                    </p>
                </div>

                {forecast.latestObservationTimestamp && (
                    <div className="text-xs text-muted-foreground">
                        Latest observation:{' '}
                        <span className="text-foreground font-medium">
                            {new Date(forecast.latestObservationTimestamp).toLocaleString()}
                        </span>
                    </div>
                )}
            </div>

            {forecast.stale && forecast.reason && (
                <div className="text-xs text-yellow-500 bg-yellow-500/10 border border-yellow-500/20 rounded-lg px-3 py-2">
                    {forecast.reason}
                </div>
            )}

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div className="rounded-lg border bg-background/50 p-3">
                    <div className="text-xs text-muted-foreground">Latest Observed</div>
                    <div className="text-xl font-bold mt-0.5">
                        {forecast.latestHealthScore != null ? forecast.latestHealthScore.toFixed(1) : '---'}
                        <span className="text-xs font-normal text-muted-foreground ml-1">/ 100</span>
                    </div>
                </div>
                <div className="rounded-lg border bg-background/50 p-3">
                    <div className="text-xs text-muted-foreground">Predicted (+{forecast.horizonMinutes}m)</div>
                    <div className="text-xl font-bold mt-0.5">
                        {forecast.predictedHealthScore != null ? forecast.predictedHealthScore.toFixed(1) : '---'}
                        <span className="text-xs font-normal text-muted-foreground ml-1">/ 100</span>
                    </div>
                </div>
                <div className="rounded-lg border bg-background/50 p-3">
                    <div className="text-xs text-muted-foreground">Estimated Change</div>
                    <div
                        className={`text-xl font-bold mt-0.5 ${
                            change > 1.5 ? 'text-green-500' : change < -1.5 ? 'text-destructive' : 'text-blue-400'
                        }`}
                    >
                        {changeFormatted}
                    </div>
                </div>
                <div className="rounded-lg border bg-background/50 p-3">
                    <div className="text-xs text-muted-foreground">Forecast Horizon</div>
                    <div className="text-xl font-bold mt-0.5">{forecast.horizonMinutes} min</div>
                </div>
            </div>

            <div className="h-64">
                <ResponsiveContainer width="100%" height="100%">
                    <LineChart data={chartData}>
                        <CartesianGrid strokeDasharray="3 3" stroke="#333" />
                        <XAxis
                            dataKey="timestamp"
                            tickFormatter={(ts) => new Date(ts).toLocaleTimeString()}
                            stroke="#888"
                            fontSize={12}
                        />
                        <YAxis domain={[0, 100]} stroke="#888" fontSize={12} />
                        <RechartsTooltip
                            contentStyle={{ backgroundColor: '#111', borderColor: '#333' }}
                            labelFormatter={(label) => new Date(String(label)).toLocaleString()}
                        />
                        <Legend />
                        <Line
                            type="monotone"
                            dataKey="observedHealth"
                            name="Observed Health"
                            stroke="#3b82f6"
                            strokeWidth={2}
                            dot={false}
                            isAnimationActive={false}
                        />
                        <Line
                            type="monotone"
                            dataKey="forecastHealth"
                            name={`Forecast (+${forecast.horizonMinutes}m)`}
                            stroke="#f59e0b"
                            strokeWidth={2}
                            strokeDasharray="5 5"
                            dot={{ r: 3 }}
                            isAnimationActive={false}
                        />
                    </LineChart>
                </ResponsiveContainer>
            </div>

            <p className="text-[11px] text-muted-foreground">
                Note: Forecasts are baseline linear trend estimates derived from recent health scores and may change as new telemetry arrives.
            </p>
        </div>
    );
}
