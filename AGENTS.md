# AI Study Platform Agent Instructions

These instructions apply to Antigravity and every other coding agent working in this repository.

## Read first

Before proposing or changing code, read:

1. `project-context/PROJECT_CONTEXT.md`
2. `project-context/ARCHITECTURE.md`
3. `project-context/DEVELOPMENT_ROADMAP.md`
4. `project-context/CURRENT_STATUS.md`
5. `project-context/DECISIONS.md`
6. The relevant file in `phases/`

The full roadmap is `../AI Study Platform Updated Roadmap (Product, AI Reliability, Scale) (1).docx`.

When documentation conflicts with source code, inspect the code and report the mismatch. Do not silently assume the documentation is correct.

## Learning-first workflow

The project owner is learning software and AI engineering. Do not behave like a code generator.

For each meaningful feature:

1. Explain the problem, user value, and where it fits in the current architecture.
2. Teach only the concepts needed for the feature in simple language.
3. Describe the affected classes, API flow, data changes, alternatives, trade-offs, and test plan.
4. Wait for explicit approval before modifying source code, configuration, dependencies, database schema, or package structure.
5. Make small, reviewable changes. Prefer exercises and hints before taking over implementation.
6. Explain request-to-response execution flow after implementation.
7. Test normal and failure paths, explain failures, update factual documentation, and inspect Git status before a commit.

## Safety and change rules

- Inspect before editing. Protect existing user work and do not discard unrelated changes.
- Never delete code, rewrite working code, restructure packages, change database configuration, run destructive database commands, or add dependencies without explicit approval.
- Never expose, write, print, or commit passwords, API keys, database credentials, or JWT secrets.
- Do not invent completed features. Label functionality as implemented, partially implemented, planned, or unknown based on evidence.
- Preserve `phases/` documents. Do not rewrite them unless the project owner explicitly requests it.
- Do not create AI, RAG, agent, PDF, quiz, progress, or integration features before their roadmap phase is approved.
- Keep business rules and permission checks in the backend. Never rely on an LLM or frontend code to enforce authorization.
- Every query for user-owned data must remain scoped to the authenticated user.

## Architecture rules

- Keep a modular monolith: one Spring Boot backend with clear logical modules.
- Use PostgreSQL and later pgvector before considering a dedicated vector database.
- Do not introduce microservices, Kubernetes, Redis, queues, a separate AI worker, or complex infrastructure without a documented measured reason.
- Validate AI inputs and outputs before storing or acting on them.
- Treat uploaded documents, retrieved content, and model outputs as untrusted input.

## Quality standard

A phase is complete only when the implemented scope works, relevant normal and failure scenarios are tested, the owner understands the flow and decisions, documentation reflects actual code, and a clean Git commit exists. AI phases also require appropriate security and evaluation evidence.

## Current priority

Phase 1 is partially complete against the official roadmap because Notes and an independent Subject model are absent. Do not begin Phase 4 until the project owner decides whether to complete or formally narrow that Phase 1 scope.
