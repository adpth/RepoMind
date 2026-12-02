"use client";

import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { Suspense, useEffect } from "react";
import { AlertCircle } from "lucide-react";

import { GitHubIcon } from "@/components/icons/github-icon";
import { BrandMark } from "@/components/layout/app-shell";
import { Alert, AlertDescription, AlertTitle } from "@/components/ui/alert";
import { buttonVariants } from "@/components/ui/button";
import { ModeToggle } from "@/components/ui/mode-toggle";
import { Spinner } from "@/components/ui/spinner";
import { useCurrentUser } from "@/hooks/use-auth";
import { getGithubLoginUrl } from "@/lib/api";

function LoginContent() {
  const params = useSearchParams();
  const router = useRouter();
  const error = params.get("error");
  const next = params.get("next") || "/dashboard";
  const { data: user, isLoading } = useCurrentUser();

  useEffect(() => {
    if (!isLoading && user) {
      router.replace(next.startsWith("/") ? next : "/dashboard");
    }
  }, [user, isLoading, next, router]);

  return (
    <div className="mx-auto flex min-h-svh w-full max-w-7xl flex-col px-6 sm:px-10 lg:px-14">
      <header className="flex min-h-20 items-center justify-between gap-4 border-b">
        <Link href="/" className="rounded-md focus-visible:outline-2">
          <BrandMark />
        </Link>
        <ModeToggle />
      </header>
      <main className="mx-auto flex w-full max-w-sm flex-1 flex-col justify-center py-14">
        <h1 className="text-4xl font-semibold tracking-tight">Sign in to RepoMind</h1>
        <p className="mt-3 text-base leading-relaxed text-muted-foreground">
          Connect your GitHub account to choose a repository.
        </p>
        {error && (
          <Alert variant="destructive" className="mt-6">
            <AlertCircle />
            <AlertTitle>Sign-in failed</AlertTitle>
            <AlertDescription>Try connecting to GitHub again.</AlertDescription>
          </Alert>
        )}
        <a
          href={getGithubLoginUrl()}
          className={buttonVariants({ size: "lg", className: "mt-7 h-11 w-full" })}
        >
          <GitHubIcon className="size-4" />
          Continue with GitHub
        </a>
      </main>
    </div>
  );
}

export default function LoginPage() {
  return (
    <Suspense fallback={<div className="grid min-h-svh place-items-center"><Spinner className="size-8" /></div>}>
      <LoginContent />
    </Suspense>
  );
}
