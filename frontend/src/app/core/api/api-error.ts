import { HttpErrorResponse } from '@angular/common/http';
import { TimeoutError } from 'rxjs';
import { ApiErrorCode } from '../contract/recipe.models';

export type ApiErrorKind = 'CONTRACT' | 'UNREACHABLE' | 'TIMEOUT' | 'UNEXPECTED';

/** `code` is present only when `kind` is `CONTRACT`. */
export interface ApiError {
  readonly kind: ApiErrorKind;
  readonly code?: ApiErrorCode;
}

const API_ERROR_CODES: readonly ApiErrorCode[] = [
  'GENERATION_IMPOSSIBLE',
  'MODEL_RESPONSE_INVALID',
  'SERVICE_UNAVAILABLE',
  'INVALID_REQUEST',
  'INGREDIENT_NOT_FOUND',
  'INGREDIENT_ALREADY_EXISTS',
];
const CODED_ERROR_STATUSES: readonly number[] = [400, 404, 409, 422, 502, 503];

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function toContractCode(error: HttpErrorResponse): ApiErrorCode | undefined {
  if (!CODED_ERROR_STATUSES.includes(error.status) || !isRecord(error.error)) {
    return undefined;
  }
  return API_ERROR_CODES.find((candidate) => candidate === error.error['code']);
}

/** Classifies a failed call into a cause the UI can describe without technical detail. */
export function toApiError(error: unknown): ApiError {
  if (error instanceof TimeoutError) {
    return { kind: 'TIMEOUT' };
  }
  if (!(error instanceof HttpErrorResponse)) {
    return { kind: 'UNEXPECTED' };
  }
  if (error.status === 0) {
    return { kind: 'UNREACHABLE' };
  }
  const code = toContractCode(error);
  return code ? { kind: 'CONTRACT', code } : { kind: 'UNEXPECTED' };
}
