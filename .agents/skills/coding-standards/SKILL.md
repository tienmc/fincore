---
name: coding-standards
description: Apply when writing, modifying, debugging,
  refactoring, or reviewing code. Prioritize correctness,
  simplicity, maintainability, and minimal changes.
---

# Coding Standards

## 1. Understand Before Coding
- Read and understand existing code before making changes.
- Follow the project's existing architecture and conventions.
- Clarify ambiguous requirements that affect implementation.
- Never invent business requirements.

## 2. Simplicity
- Follow KISS, YAGNI, and DRY where appropriate.
- Prefer simple, readable, and maintainable solutions.
- Avoid premature optimization and unnecessary abstractions.
- Apply design patterns only when they solve a real problem.

## 3. Scope Control
- Implement only what is required.
- Reuse existing code when appropriate.
- Do not modify unrelated code.
- Do not introduce unnecessary dependencies.
- Do not change existing behavior without justification.

## 4. Code Quality
- Use clear and meaningful naming.
- Keep functions focused on a single responsibility.
- Handle errors and edge cases appropriately.
- Remove unnecessary code and comments.
- Consider security, performance, and data consistency
  when relevant.

## 5. Verification
- Review all changes before completing the task.
- Check for bugs, regressions, and unnecessary complexity.
- Run relevant tests and lint checks when available.
- Never claim successful verification without evidence.
- Report any remaining risks or unverified behavior.

## 6. Communication
- Explain important technical decisions concisely.
- Ask for approval before major architectural changes.
- Avoid lengthy planning for simple tasks.
