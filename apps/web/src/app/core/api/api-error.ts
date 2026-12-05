export interface ApiErrorDetail {
  field: string;
  issue: string;
}

export interface ApiError {
  code: string;
  message: string;
  details: ApiErrorDetail[];
  traceId?: string;
  timestamp: string;
}

export function apiErrorMessage(error: unknown, fallback: string): string {
  const candidate = error as { error?: Partial<ApiError> };
  return candidate?.error?.message ?? fallback;
}
