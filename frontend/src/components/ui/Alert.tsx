import type { HTMLAttributes, ReactNode } from "react";

export type AlertVariant = "info" | "success" | "warning" | "error";

export interface AlertProps
  extends Omit<HTMLAttributes<HTMLDivElement>, "title"> {
  variant?: AlertVariant;
  title?: ReactNode;
}

const styles: Record<AlertVariant, string> = {
  info: "border-info bg-info-soft text-info-strong",
  success: "border-success bg-success-soft text-success-strong",
  warning: "border-warning bg-warning-soft text-warning-strong",
  error: "border-danger bg-danger-soft text-danger-strong",
};

export function Alert({
  variant = "info",
  title,
  className = "",
  children,
  role,
  ...rest
}: AlertProps) {
  // Errors interrupt (alert); other variants are polite (status).
  const resolvedRole = role ?? (variant === "error" ? "alert" : "status");
  return (
    <div
      role={resolvedRole}
      className={`rounded-md border-l-4 px-4 py-3 text-sm ${styles[variant]} ${className}`}
      {...rest}
    >
      {title && <p className="font-semibold">{title}</p>}
      {children && <div className={title ? "mt-1" : undefined}>{children}</div>}
    </div>
  );
}
