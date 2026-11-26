import { HttpErrorResponse } from '@angular/common/http';
import { TimeoutError } from 'rxjs';
import { toApiError } from './api-error';

function httpError(status: number, body: unknown): HttpErrorResponse {
  return new HttpErrorResponse({ status, error: body });
}

describe('toApiError', () => {
  it.each([
    [422, 'GENERATION_IMPOSSIBLE'],
    [502, 'MODEL_RESPONSE_INVALID'],
    [503, 'SERVICE_UNAVAILABLE'],
    [400, 'INVALID_REQUEST'],
    [404, 'INGREDIENT_NOT_FOUND'],
    [409, 'INGREDIENT_ALREADY_EXISTS'],
  ])('classifies HTTP %i with a known code as CONTRACT', (status, code) => {
    expect(toApiError(httpError(status, { code, message: 'details' }))).toEqual({
      kind: 'CONTRACT',
      code,
    });
  });

  it('classifies a known code with an inconsistent status as UNEXPECTED', () => {
    expect(toApiError(httpError(500, { code: 'GENERATION_IMPOSSIBLE' }))).toEqual({
      kind: 'UNEXPECTED',
    });
  });

  it('classifies status 0 as UNREACHABLE', () => {
    expect(toApiError(httpError(0, new ProgressEvent('error')))).toEqual({ kind: 'UNREACHABLE' });
  });

  it('classifies a rxjs TimeoutError as TIMEOUT', () => {
    expect(toApiError(new TimeoutError())).toEqual({ kind: 'TIMEOUT' });
  });

  it('classifies another status as UNEXPECTED', () => {
    expect(toApiError(httpError(500, null))).toEqual({ kind: 'UNEXPECTED' });
  });

  it('classifies a non-conforming body as UNEXPECTED', () => {
    expect(toApiError(httpError(422, 'oops'))).toEqual({ kind: 'UNEXPECTED' });
  });

  it('classifies an unknown code as UNEXPECTED', () => {
    expect(toApiError(httpError(422, { code: 'SOMETHING_ELSE' }))).toEqual({ kind: 'UNEXPECTED' });
  });

  it.each([['text'], [42], [null], [undefined], [new Error('boom')]])(
    'classifies the non-HTTP value %j as UNEXPECTED',
    (value) => {
      expect(toApiError(value)).toEqual({ kind: 'UNEXPECTED' });
    },
  );
});
