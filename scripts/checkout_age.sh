#!/bin/bash
# Says so when the checkout in $1 is behind its branch on origin. A cloud session can start on a copy that is
# days old, and would then plan and build what already exists (docs/handoff.md §8: it happened twice).
#
# Only fetches and reports: it never moves the branch, and never fails, so it can't stop a session from starting.
# Prints to standard output, which is what a SessionStart hook hands to the session.
set -u
cd "${1:-.}" || exit 0

branch="$(git symbolic-ref --quiet --short HEAD)" || exit 0
remote="origin/$branch"

if ! timeout 60 git fetch --quiet origin "+refs/heads/$branch:refs/remotes/$remote" 2>/dev/null; then
  echo "Checkout: couldn't ask origin whether '$branch' is up to date. Run 'git fetch origin' before trusting the docs."
  exit 0
fi
[ "$(git rev-parse HEAD)" = "$(git rev-parse "$remote")" ] && exit 0

# Two shallow copies share no history that git can see, and it would call each one ahead of the other.
if [ "$(git rev-parse --is-shallow-repository)" = "true" ]; then
  timeout 120 git fetch --quiet --unshallow origin "+refs/heads/$branch:refs/remotes/$remote" 2>/dev/null
fi

behind="$(git rev-list --count "HEAD..$remote")"
own="$(git rev-list --count "$remote..HEAD")"
[ "$behind" -eq 0 ] && exit 0

echo "Checkout: this copy is $behind commits behind $remote. The docs and code here are out of date."
if [ "$own" -eq 0 ]; then
  echo "Before anything else: git merge --ff-only $remote"
else
  echo "It also has $own commits of its own, so look at both sides before merging."
fi
exit 0
