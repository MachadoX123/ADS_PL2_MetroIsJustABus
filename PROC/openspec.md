# OpenSpec Usage: Creating a Spec

Assumes the project is already initialized (`openspec init` done, skills generated for your coding tool). No installation steps here.

## The Cycle

Every spec goes through the same loop: **propose → review → apply → archive**. Specs are never written directly into `openspec/specs/`; they arrive there only when a completed change is archived.

```
/openspec-propose  →  review + validate  →  /openspec-apply  →  /openspec-archive
     (plan)             (your gate)            (build)             (merge into specs)
```

## Steps

1. Explore (optional). If the problem is unclear, run `/openspec-explore` and discuss before committing to a plan.

2. Propose. Run `/openspec-propose <change-name>` and describe what you want in plain words. The agent generates a change folder:

   ```
   openspec/changes/<change-name>/
   ├── proposal.md      # why and what
   ├── design.md        # technical approach
   ├── tasks.md         # implementation checklist
   └── specs/
       └── <capability>/
           └── spec.md  # delta spec: only what changes
   ```

3. Review before any code exists. Check that the delta spec states the behavior you actually want and that every task has a verification step. Edit wrong content in chat or directly in the files.

4. Validate. Run in the terminal:

   ```
   openspec validate <change-name>
   ```

   This checks structure (sections, requirement format, delta placement), not whether the content is correct.

5. Apply. Run `/openspec-apply`. The agent implements the tasks in order and ticks them off in `tasks.md`.

6. Archive. When done and tested, run `/openspec-archive`. The delta spec merges into `openspec/specs/<capability>/spec.md`, and the change folder moves to `openspec/changes/archive/YYYY-MM-DD-<change-name>/`.

## Delta Spec Rules

- Delta specs use `## ADDED Requirements`, `## MODIFIED Requirements`, or `## REMOVED Requirements` sections.
- Requirements are written as: `### Requirement: <name>` followed by a sentence containing "The system SHALL ...".
- Scenarios are written as: `#### Scenario: <name>` with `- **WHEN** ...` and `- **THEN** ...` bullets.
- A delta section must live at `specs/<capability>/spec.md` inside the change folder. Any other location is rejected by validate and archive.
- A change with no spec deltas (pure refactor, tooling, docs) must set `skip_specs: true` in its `.openspec.yaml`, or validation fails.

## Command Reference

| Command | Purpose |
| --- | --- |
| `/openspec-explore` | Think through a problem before proposing |
| `/openspec-propose <name>` | Generate proposal, delta specs, design, tasks |
| `/openspec-apply` | Implement the tasks and tick them off |
| `/openspec-archive` | Merge deltas into `specs/`, move change to archive |
| `openspec validate <name>` | Check change structure (terminal) |
| `openspec list --specs` | Show existing capabilities and requirements (terminal) |
| `openspec show <capability>` | Display a current spec (terminal) |

Command names vary slightly per coding tool (Vibe: `/openspec-propose`; Codex: `$openspec-propose`). The change folders and specs are identical everywhere.

## Rules of Thumb

- One change folder per feature. Do not mix unrelated requirements into one change.
- Map each change to a branch and a PR; archive after merge.
- Nothing archives automatically. Archiving is your explicit confirmation, and it refuses to run with unticked tasks.
- Never edit `openspec/specs/` except when bootstrapping content that is not tied to a change.
- Put project conventions and per-artifact rules in `openspec/config.yaml`; they are injected into every planning request.
