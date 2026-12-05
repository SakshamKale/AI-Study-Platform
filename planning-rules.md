# Antigravity Planning Rules

These rules apply whenever Antigravity is asked to analyze, investigate, or create an implementation plan for this project.

## 1. Understand the project first
- Read `AGENTS.md` and all required project-context files.
- Read the relevant phase document.
- Inspect the actual source code before making assumptions.
- Check Git status and preserve existing user changes.
- Identify differences between documentation and implementation.

## 2. Analyze before planning
- Understand the current implementation and architecture.
- Identify what is already implemented, partially implemented, and missing.
- Check dependencies and prerequisites from the roadmap.
- Do not propose features outside the approved phase.

## 3. Create a detailed implementation plan

For each proposed change, explain:

1. Problem being solved and user value.
2. Concepts the project owner should understand.
3. Files and classes that may need modification or creation.
4. Expected API and request-response flow.
5. Database or schema impact, if any.
6. Alternatives and trade-offs.
7. Security and validation considerations.
8. Normal and failure test scenarios.
9. Documentation that needs updating.

Break large tasks into small, independently reviewable steps.

## 4. Learning-first approach
- Explain technical concepts in beginner-friendly language.
- Explain why a particular approach is recommended.
- Identify what the project owner can implement independently.
- Do not hide complexity or make unexplained architectural decisions.

## 5. Planning restrictions
- Do not modify source code, configuration, dependencies, database schema, or package structure while planning.
- Do not execute implementation steps.
- Do not commit or push changes.
- Do not assume approval from a request to create a plan.

## 6. Approval before implementation

Finish the plan with:
- Proposed implementation sequence.
- Expected files affected.
- Risks and open questions.
- Tests required.
- A clear request for approval.

Wait for explicit approval before implementing anything.