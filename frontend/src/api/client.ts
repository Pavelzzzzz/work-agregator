import axios from "axios";

export const API_BASE = "/api";

const apiClient = axios.create({
  baseURL: API_BASE,
  timeout: 10000,
  headers: { "Content-Type": "application/json" },
});

/**
 * Generous timeout for AI cover-letter generation: the backend gives LM Studio 120 s,
 * so the browser must not cut the request off after the default 10 s.
 */
export const AI_TIMEOUT_MS = 180000;

export default apiClient;
