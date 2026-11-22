import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Focused Study",
  description: "A calm place to organise what you want to learn.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en">
      <body>{children}</body>
    </html>
  );
}
