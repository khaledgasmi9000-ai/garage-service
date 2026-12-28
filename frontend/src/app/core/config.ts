declare global {
  interface Window {
    garageConfig: { gateway: string; keycloak: string };
  }
}

/** Loaded by index.html from config.js, so that one build runs at any address. */
export const config = window.garageConfig ?? { gateway: '', keycloak: '' };
