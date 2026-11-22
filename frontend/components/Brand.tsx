import Link from "next/link";

export function Brand() {
  return <Link className="brand" href="/topics"><span className="brand-mark" aria-hidden="true">▰</span><span>Focused Study</span></Link>;
}
