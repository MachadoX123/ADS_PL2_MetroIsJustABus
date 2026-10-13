# .ai/steering/conventions.md

## Conventions — MetroIsJustABus

## API

- REST routes at /api/v1/{resource}, plural: /api/v1/tasks
- Every route declares a Zod schema for input AND output on register
- Errors follow one shape:
  { "error": { "code": "TASK_NOT_FOUND", "message": "..." } }
- Codes: 400 validation, 401 no auth, 403 no permission,
  404 not found, 409 conflict, 422 business rule

## Database

- Tables in plural snake_case; columns snake_case
- Every table: id (cuid), created_at, updated_at
- Soft delete only where the spec requires (deleted_at)
- Migrations are never edited after they are applied

## Code
