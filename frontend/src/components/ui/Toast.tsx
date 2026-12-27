"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";

export type ToastVariant = "info" | "success" | "error";

interface ToastItem {
  id: number;
  message: string;
  variant: ToastVariant;
}

interface ToastContextValue {
  showToast: (message: string, variant?: ToastVariant) => void;
}

const ToastContext = createContext<ToastContextValue | null>(null);

const DURATION_MS = 5000;

const styles: Record<ToastVariant, string> = {
  info: "border-info",
  success: "border-success",
  error: "border-danger",
};

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const nextId = useRef(0);
  const timers = useRef(new Map<number, ReturnType<typeof setTimeout>>());

  useEffect(() => {
    const pending = timers.current;
    return () => {
      pending.forEach(clearTimeout);
      pending.clear();
    };
  }, []);

  const dismiss = useCallback((id: number) => {
    const timer = timers.current.get(id);
    if (timer !== undefined) {
      clearTimeout(timer);
      timers.current.delete(id);
    }
    setToasts((current) => current.filter((t) => t.id !== id));
  }, []);

  const pause = useCallback((id: number) => {
    clearTimeout(timers.current.get(id));
    timers.current.delete(id);
  }, []);

  const startTimer = useCallback(
    (id: number) => {
      clearTimeout(timers.current.get(id));
      timers.current.set(
        id,
        setTimeout(() => dismiss(id), DURATION_MS),
      );
    },
    [dismiss],
  );

  const showToast = useCallback(
    (message: string, variant: ToastVariant = "info") => {
      const id = nextId.current++;
      setToasts((current) => [...current, { id, message, variant }]);
      startTimer(id);
    },
    [startTimer],
  );

  const value = useMemo(() => ({ showToast }), [showToast]);

  return (
    <ToastContext.Provider value={value}>
      {children}
      <div className="pointer-events-none fixed inset-x-4 bottom-4 z-50 flex flex-col items-end gap-2 sm:left-auto sm:w-96">
        {/* Polite live region stays mounted so additions are announced. */}
        <div
          role="status"
          aria-atomic="false"
          className="flex w-full flex-col gap-2"
        >
          {toasts
            .filter((t) => t.variant !== "error")
            .map((toast) => (
              <ToastView
                key={toast.id}
                toast={toast}
                onDismiss={dismiss}
                onPause={pause}
                onResume={startTimer}
              />
            ))}
        </div>
        {toasts
          .filter((t) => t.variant === "error")
          .map((toast) => (
            <ToastView
              key={toast.id}
              toast={toast}
              onDismiss={dismiss}
              onPause={pause}
              onResume={startTimer}
              role="alert"
            />
          ))}
      </div>
    </ToastContext.Provider>
  );
}

function ToastView({
  toast,
  onDismiss,
  onPause,
  onResume,
  role,
}: {
  toast: ToastItem;
  onDismiss: (id: number) => void;
  onPause: (id: number) => void;
  onResume: (id: number) => void;
  role?: "alert";
}) {
  const holds = useRef(new Set<"hover" | "focus">());

  // Leave time to read the message or reach the button: the timer only restarts
  // once neither the mouse nor the focus is on the toast.
  function hold(reason: "hover" | "focus") {
    holds.current.add(reason);
    onPause(toast.id);
  }

  function release(reason: "hover" | "focus") {
    holds.current.delete(reason);
    if (holds.current.size === 0) onResume(toast.id);
  }

  return (
    <div
      role={role}
      onMouseEnter={() => hold("hover")}
      onMouseLeave={() => release("hover")}
      onFocus={() => hold("focus")}
      onBlur={() => release("focus")}
      className={`pointer-events-auto flex w-full items-start justify-between gap-3 rounded-md border-l-4 bg-surface px-4 py-3 text-sm text-foreground shadow-lg ring-1 ring-border ${styles[toast.variant]}`}
    >
      <p className="min-w-0 self-center break-words">{toast.message}</p>
      <button
        type="button"
        onClick={() => onDismiss(toast.id)}
        aria-label="Fermer la notification"
        className="inline-flex size-8 shrink-0 items-center justify-center rounded text-lg text-muted-foreground hover:text-foreground focus-visible:outline-2 focus-visible:outline-ring"
      >
        <span aria-hidden="true">×</span>
      </button>
    </div>
  );
}

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error("useToast must be used within a ToastProvider");
  return ctx;
}
