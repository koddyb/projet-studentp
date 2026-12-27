import { Suspense } from "react";
import type { Metadata } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import { NavBar } from "@/components/layout/NavBar";
import { ToastProvider } from "@/components/ui/Toast";
import { SessionProvider } from "@/lib/session";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  title: "Gestion de formations",
  description: "Application de gestion des formations, étudiants, formateurs et inscriptions.",
};

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html
      lang="fr"
      className={`${geistSans.variable} ${geistMono.variable} h-full antialiased`}
    >
      <body className="min-h-full flex flex-col">
        <ToastProvider>
          <SessionProvider>
            {/* The bar reads the URL, which is unknown while prerendering. */}
            <Suspense fallback={null}>
              <NavBar />
            </Suspense>
            {children}
          </SessionProvider>
        </ToastProvider>
      </body>
    </html>
  );
}
