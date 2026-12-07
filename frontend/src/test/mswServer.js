import { beforeAll, afterEach, afterAll } from 'vitest';
import { setupServer } from 'msw/node';

export const API_ORIGIN = 'http://localhost:8080';

/**
 * Shared MSW server instance for frontend API integration tests.
 * Uses strict onUnhandledRequest: 'error' to ensure zero accidental network calls.
 */
export const mswServer = setupServer();

export function installMswLifecycle() {
  beforeAll(() => {
    mswServer.listen({ onUnhandledRequest: 'error' });
  });

  afterEach(() => {
    mswServer.resetHandlers();
  });

  afterAll(() => {
    mswServer.close();
  });
}
