"use client";
import { useEffect, useState } from "react";
export function useDemoAgent() {
  const [demoAgent, setDemoAgent] = useState(false);
  useEffect(() => {
    const sync = () => setDemoAgent(sessionStorage.getItem("momken_demo_agent") === "1");
    sync();
    window.addEventListener("momken-admin-role-change", sync);
    return () => window.removeEventListener("momken-admin-role-change", sync);
  }, []);
  return demoAgent;
}
