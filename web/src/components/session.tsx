import { createContext, useContext } from "react";
import type { User } from "../lib/api";

export const Session = createContext<User | null>(null);
/** The signed-in user. Only used on pages that are shown after signing in. */
export const useUser = () => useContext(Session)!;
