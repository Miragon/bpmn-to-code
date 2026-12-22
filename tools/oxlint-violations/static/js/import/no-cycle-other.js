import { own } from "./no-cycle.js";

export const other = () => own;
