# AI Usage

> **Note to self before submitting:** this file needs to reflect what *you*
> actually did while building this — which parts you asked AI for, what you
> kept, what you threw out and why, and how you satisfied yourself the code
> is correct. The scaffold below is a starting structure with real technical
> content from the build, not a finished answer — read it, adjust anything
> that doesn't match what you actually did, and add your own specifics
> (exact prompts, what you changed by hand, anything you built without AI at
> all). A generic or padded-out version of this file is easy for a reviewer
> to spot.

## Tools used

- [Fill in: Claude / ChatGPT / Copilot / etc. — be specific about which
  tool(s) and roughly how much of the build each covered.]

## How I gave the tools context

- [e.g. pasted the assignment PDF up front so suggestions stayed scoped to
  the actual requirements; iterated file-by-file rather than asking for the
  whole project at once so I could review each piece before moving on.]

## Suggestions accepted vs rejected

Three real examples from this build:

**1. Concurrency approach — accepted with modification**
AI suggested a conditional `UPDATE ... WHERE available_units >= :qty` for
the atomic decrement, instead of `SELECT` then check-then-`UPDATE` in
application code. Accepted: it's the simplest correct option — MySQL
guarantees the WHERE-guarded write is atomic per row, so it closes the race
without any explicit locking. [Note what you changed, if anything, e.g. the
naming, the return-value handling, adding the mirrored `increment` method
for cancel/expire.]

**2. `synchronized` for concurrency control — rejected**
If a suggestion proposed a `synchronized` block/method around the
hold-creation logic to prevent overselling: rejected, because `synchronized`
only enforces mutual exclusion within a single JVM. The moment this service
runs as more than one instance (which any real "drop" at scale would need),
two instances could each pass their own local lock and both decrement past
zero. The atomic DB-level UPDATE is correct regardless of how many app
instances are running.

**3. `@Transactional(isolation = SERIALIZABLE)` — rejected**
If suggested as a way to guarantee correctness: rejected as overkill.
`SERIALIZABLE` isolation would prevent the race too, but it serializes *all*
transactions touching the table, which kills throughput exactly when a drop
is busiest — the opposite of what you want under load. The conditional
UPDATE gets the same correctness guarantee at the row level without
penalizing unrelated concurrent requests.

[Replace/expand these with your actual accept/reject decisions — the ones
above are representative of what came up in scoping this design, but yours
should reflect specific moments where you looked at a suggestion and made a
call. Good candidates: test scaffolding you edited for real method
signatures, a caching TTL suggestion you tuned, an exception-handling
approach you simplified.]

## How I verified correctness

- [e.g. traced through the hold → confirm → cancel state machine manually
  against the test cases; reasoned through the race condition by hand
  (two concurrent decrements, only one WHERE clause can match) rather than
  trusting the suggestion at face value; ran the test suite and read every
  assertion rather than just checking it was green; manually hit the API
  with curl against `docker-compose up` and watched the available_units
  change in MySQL directly.]

## What I'd flag as AI's biggest limitation on this task

- [Your honest take — e.g. AI is confident about concurrency patterns that
  sound right but don't hold up until you trace the actual failure mode by
  hand; or it defaults to the "textbook" solution (SERIALIZABLE, distributed
  locks) unless pushed toward the simplest thing that's actually correct
  for the stated scale.]
