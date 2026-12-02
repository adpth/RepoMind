"use client";

import Link from "next/link";

import { RepoCard } from "@/components/dashboard/repo-card";
import { Skeleton } from "@/components/ui/skeleton";
import { useRepos } from "@/hooks/use-repos";

export function OverviewDashboard() {
  const { data: repos = [], isLoading, isError } = useRepos();
  const recent = repos
    .flatMap((repo) => repo.indexedAt ? [{ repo, indexedAt: Date.parse(repo.indexedAt) }] : [])
    .sort((a, b) => b.indexedAt - a.indexedAt)
    .slice(0, 3);
  const counts = [
    { label: "Connected", value: repos.length },
    { label: "Ready", value: repos.filter((repo) => repo.indexStatus === "READY").length },
    { label: "Indexing", value: repos.filter((repo) => repo.indexStatus === "INDEXING").length },
    { label: "Failed", value: repos.filter((repo) => repo.indexStatus === "FAILED").length },
  ];

  return (
    <div className="mx-auto w-full max-w-6xl space-y-8 p-4 md:p-8">
      {isError && (
        <p role="alert" className="border-l-2 border-destructive pl-3 text-sm text-destructive">
          Couldn’t load repositories.
        </p>
      )}
      {!isError && (
        <dl className="grid grid-cols-2 overflow-hidden rounded-lg border bg-card sm:grid-cols-4">
          {counts.map(({ label, value }) => (
            <div key={label} className="border-b px-4 py-4 odd:border-r last:border-b-0 nth-last-2:border-b-0 sm:border-r sm:border-b-0 sm:last:border-r-0 sm:px-6">
              <dt className="text-sm text-muted-foreground">{label}</dt>
              <dd className="mt-2 font-heading text-2xl font-semibold tabular-nums">
                {isLoading ? <Skeleton className="h-8 w-10" /> : value}
              </dd>
            </div>
          ))}
        </dl>
      )}
      <section aria-labelledby="recent-repos" className="space-y-4">
        <div className="flex flex-wrap items-baseline justify-between gap-2">
          <h2 id="recent-repos" className="font-heading text-xl font-semibold">Recently indexed</h2>
          <Link href="/dashboard" className="text-sm font-medium text-primary hover:underline">
            All repositories
          </Link>
        </div>
        {isLoading ? (
          <Skeleton className="h-40 w-full" />
        ) : recent.length > 0 ? (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {recent.map(({ repo }) => <RepoCard key={repo.id} repo={repo} />)}
          </div>
        ) : !isError && (
          <p className="border-y py-6 text-sm text-muted-foreground">
            Your indexed repositories will appear here.
          </p>
        )}
      </section>
    </div>
  );
}
