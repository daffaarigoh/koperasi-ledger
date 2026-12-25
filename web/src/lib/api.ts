import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRef } from "react";
import { useNavigate } from "react-router";
import type { components } from "./api-types";

type Schemas = components["schemas"];
export type User = Schemas["UserView"];
export type SetupState = Schemas["SetupState"];
export type AccountRow = Schemas["AccountRow"];
export type NewAccount = Schemas["NewAccount"];
export type Role = User["role"];
export type LoanRow = Schemas["LoanRow"];
export type LoanView = Schemas["LoanView"];
export type Simulation = Schemas["Simulation"];
export type MemberRow = Schemas["MemberRow"];
export type MemberView = Schemas["MemberView"];
export type Entry = Schemas["Entry"];
export type EntryPage = Schemas["EntryPage"];
export type TrialBalance = Schemas["TrialBalance"];
export type Arrear = Schemas["Arrear"];
export type AuditPage = Schemas["AuditPage"];

export class ApiError extends Error {
  readonly status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

const csrfToken = () => document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]+)/)?.[1] ?? "";

export async function api<T>(path: string, body?: object, key?: string): Promise<T> {
  let response: Response;
  try {
    response = await fetch(`/api${path}`, body ? {
      method: "POST", body: JSON.stringify(body),
      headers: { "content-type": "application/json", "x-xsrf-token": decodeURIComponent(csrfToken()), ...(key && { "idempotency-key": key }) },
    } : undefined);
  } catch {
    throw new ApiError(0, "Tidak bisa terhubung ke server. Periksa koneksimu, lalu coba lagi.");
  }
  const data = await response.json().catch(() => null) as unknown;
  if (response.ok) return data as T;
  const detail = (data as { detail?: string; title?: string } | null)?.detail;
  if (response.status === 403 && !detail) throw new ApiError(403, "Kamu tidak punya izin untuk ini.");
  throw new ApiError(response.status, response.status < 500 && detail ? detail : "Ada gangguan di server. Coba lagi sebentar lagi.");
}

export const useApi = <T>(path: string | null) =>
  useQuery<T, ApiError>({ queryKey: [path], queryFn: () => api<T>(path!), enabled: path !== null });

/**
 * Sends a change, then reloads what is on screen. Trying the same change again after a lost connection
 * uses the same key, so the server never does it twice.
 */
export function useSend<T, B extends object = object>(path: string) {
  const queries = useQueryClient();
  const last = useRef<{ text: string; key: string } | null>(null);
  return useMutation<T, ApiError, B>({
    mutationFn: body => {
      const text = path + JSON.stringify(body);
      if (last.current?.text !== text) last.current = { text, key: crypto.randomUUID() };
      return api<T>(path, body, last.current.key);
    },
    onSuccess: () => {
      last.current = null;
      return queries.invalidateQueries();
    },
  });
}

/** Signs in, or signs in again after a new password. Everything loaded for the earlier user is forgotten. */
export function useSignIn(path: "/auth/login" | "/auth/password", onDone?: () => void) {
  const queries = useQueryClient();
  const navigate = useNavigate();
  return useMutation<User, ApiError, object>({
    mutationFn: body => api<User>(path, body),
    onSuccess: user => {
      queries.removeQueries({ predicate: query => query.queryKey[0] !== "/auth/me" });
      queries.setQueryData(["/auth/me"], user);
      if (onDone) onDone();
      else void navigate("/", { replace: true });
    },
  });
}
