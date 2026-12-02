import Link from "next/link";
import { ArrowUpRight, ChevronDown, FileCode2 } from "lucide-react";

import { GitHubIcon } from "@/components/icons/github-icon";
import { BrandMark } from "@/components/layout/app-shell";
import { ModeToggle } from "@/components/ui/mode-toggle";
import { buttonVariants } from "@/components/ui/button";
import { getGithubLoginUrl } from "@/lib/api";

const sample = [
  "export function canEditNote(note: Note, user: User) {",
  "  if (note.archived) return false;",
  "  return note.ownerId === user.id;",
  "}",
];

export default function HomePage() {
  return (
    <div className="mx-auto flex min-h-svh w-full max-w-[88rem] flex-col px-5 sm:px-10 lg:px-16">
      <header className="flex min-h-20 items-center justify-between gap-4 border-b">
        <BrandMark />
        <nav aria-label="Account" className="flex items-center gap-2">
          <ModeToggle />
          <Link href="/login" className={buttonVariants({ variant: "ghost" })}>
            Sign in
          </Link>
        </nav>
      </header>

      <main className="grid flex-1 items-center gap-10 py-12 lg:grid-cols-[1fr_1.05fr] lg:gap-16 lg:py-24">
        <section className="min-w-0">
          <h1 className="max-w-[12ch] font-heading text-[clamp(3rem,6.2vw,6.25rem)] leading-[0.96] font-semibold tracking-[-0.06em]">
            Get oriented in unfamiliar code.
          </h1>
          <p className="mt-6 max-w-[37ch] text-base leading-relaxed text-muted-foreground sm:text-lg">
            Ask a question about a GitHub repository and follow the answer to the lines that explain it.
          </p>
          <a href={getGithubLoginUrl()} className={buttonVariants({ size: "lg", className: "mt-8 h-12 gap-3 px-4" })}>
            <GitHubIcon className="size-4" />
            Continue with GitHub
            <ArrowUpRight aria-hidden="true" className="size-4" />
          </a>
        </section>

        <section aria-labelledby="example-title" className="min-w-0 overflow-hidden rounded-lg border bg-card">
          <div className="flex items-center justify-between gap-3 border-b bg-muted px-4 py-3 text-sm sm:px-6">
            <h2 id="example-title" className="font-medium">Sample repository</h2>
            <span className="font-mono text-xs text-muted-foreground">field-notes</span>
          </div>
          <div className="px-4 py-6 sm:px-6">
            <p className="font-heading text-xl leading-snug font-semibold tracking-tight sm:text-2xl">
              Can I edit an archived note?
            </p>
            <p className="mt-3 text-sm leading-relaxed text-muted-foreground sm:text-base">
              Archived notes are read-only, even for their owner. For active notes, editing is limited to the owner.
            </p>
          </div>
          <details open className="group border-t bg-[#19241d] text-[#e7eee6]">
            <summary className="flex min-h-12 cursor-pointer list-none items-center gap-2 px-4 py-3 marker:content-none focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-[#a8d6a1] sm:px-6 [&::-webkit-details-marker]:hidden">
              <FileCode2 aria-hidden="true" className="size-4 shrink-0 text-[#a8d6a1]" />
              <span className="min-w-0 flex-1 truncate font-mono text-xs sm:text-sm">notes/permissions.ts</span>
              <span className="shrink-0 font-mono text-xs text-[#a8d6a1]">L12–15</span>
              <ChevronDown aria-hidden="true" className="size-4 shrink-0 group-open:rotate-180" />
            </summary>
            <pre tabIndex={0} aria-label="Sample source excerpt" className="overflow-x-auto border-t border-white/15 py-3 text-xs leading-7 focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-[#a8d6a1]">
              <code>
                {sample.map((line, index) => (
                  <span key={line} className={index === 1 ? "block min-w-max bg-[#304735] pr-4" : "block min-w-max pr-4"}>
                    <span aria-hidden="true" className="inline-block w-10 text-center text-[#a8d6a1] sm:w-12">{12 + index}</span>
                    {line}
                  </span>
                ))}
              </code>
            </pre>
          </details>
        </section>
      </main>

      <footer className="border-t py-5 text-sm text-muted-foreground">Built by Tharun</footer>
    </div>
  );
}
