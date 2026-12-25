import NumberFlow from "@number-flow/react";
import { useEffect, useState } from "react";

/** An amount whose digits roll into place, and roll again when it changes. */
export function Money({ value, className }: { value: number; className?: string }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    const frame = requestAnimationFrame(() => setShown(value));
    return () => cancelAnimationFrame(frame);
  }, [value]);
  return <NumberFlow value={shown} locales="id-ID" prefix="Rp" format={{ maximumFractionDigits: 0 }} className={className} willChange />;
}
