import { Bot, Sparkles } from 'lucide-react';
import type { Machine } from '../../types';

interface SuggestedQuestionsProps {
    machines?: Machine[];
    selectedMachineCode?: string | null;
    onSelectQuestion: (question: string) => void;
    disabled?: boolean;
}

export function SuggestedQuestions({
    machines,
    selectedMachineCode,
    onSelectQuestion,
    disabled = false,
}: SuggestedQuestionsProps) {
    const targetMachineCode = selectedMachineCode || machines?.[0]?.machineCode;

    const questions = targetMachineCode
        ? [
              {
                  title: 'Machine Health Analysis',
                  prompt: `Analyze the current health of machine ${targetMachineCode}.`,
              },
              {
                  title: 'Sensor Telemetry Review',
                  prompt: `Explain the latest sensor readings for machine ${targetMachineCode}.`,
              },
              {
                  title: 'Maintenance Actions',
                  prompt: `What maintenance actions are recommended for machine ${targetMachineCode}?`,
              },
              {
                  title: 'Failure Risk Assessment',
                  prompt: `Explain the failure probability of machine ${targetMachineCode}.`,
              },
          ]
        : [
              {
                  title: 'Vibration Diagnostics',
                  prompt: 'What causes abnormal vibration in industrial motors?',
              },
              {
                  title: 'Bearing Inspection',
                  prompt: 'What inspection procedures are recommended for suspected bearing wear?',
              },
              {
                  title: 'Thermal Anomalies',
                  prompt: 'What are the common causes of elevated motor temperature and how should they be inspected?',
              },
              {
                  title: 'Safety Precautions',
                  prompt: 'What lockout/tagout and safety precautions should be followed before motor maintenance?',
              },
          ];

    return (
        <div className="flex flex-col items-center justify-center h-full max-w-2xl mx-auto px-4 py-8 text-center">
            <div className="h-14 w-14 rounded-2xl bg-secondary border border-border flex items-center justify-center mb-5 shadow-sm">
                <Bot className="h-7 w-7 text-primary" />
            </div>

            <h3 className="text-2xl font-bold tracking-tight text-foreground mb-2">
                How can I assist you?
            </h3>
            <p className="text-sm text-muted-foreground max-w-lg mb-8 leading-relaxed">
                Ask about real-time machine health scores, sensor telemetry, ML failure predictions,
                or maintenance procedures grounded in technical documentation.
            </p>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 w-full text-left">
                {questions.map((item) => (
                    <button
                        key={item.prompt}
                        type="button"
                        disabled={disabled}
                        onClick={() => onSelectQuestion(item.prompt)}
                        className="group rounded-xl border border-border bg-card p-4 hover:border-primary/50 hover:bg-secondary/40 transition-all text-left disabled:opacity-50 disabled:cursor-not-allowed"
                    >
                        <div className="flex items-center gap-2 text-xs font-semibold text-primary mb-1.5">
                            <Sparkles className="h-3.5 w-3.5 text-muted-foreground group-hover:text-primary transition-colors" />
                            <span>{item.title}</span>
                        </div>
                        <p className="text-sm text-muted-foreground group-hover:text-foreground transition-colors leading-snug">
                            {item.prompt}
                        </p>
                    </button>
                ))}
            </div>
        </div>
    );
}
