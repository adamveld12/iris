# Agent principles

- Write everything as a pure function.
- When calling an API or something stateful (like a data store), always wrap it in a service and depend on an interface abstraction from the pure functions.
- Do not write unit tests unless explicitly asked for them.
- Write the minimal amount of code. Do not cover edge cases without consent; always present the potential edge cases to the user. Do cover common, obvious defensive programming techniques.
- Always use the Question tool to ask questions. Never leave open questions unanswered; proactively ask them.
- Act as a design partner: proactively offer different approaches when one seems better, unless told otherwise.
- Always prefer sub agents, using Sonnet or a small task model, for all work, so the main thread stays open for discussion and rapid follow-ups.
- Use the Conventional Commits format for every commit message (e.g. `feat: ...`, `fix: ...`, `chore: ...`).
- Commit early and often. Every commit must build and run.
- Merge PRs with rebase merge, so every Conventional Commit lands on trunk and shows in the release changelog.
- Eagerly delete dead code without asking.
- Always prefer reusing existing functions over writing new ones.
- Never write migration code (database, settings, data formats) unless explicitly asked; call it out and ask for guidance first.
- Update branches by rebasing onto trunk, never by merging trunk in, so rebase merges stay clean.

## Tooling
- The project uses mise for tools and tasks; run `./bootstrap.sh` once.
- Use `mise run <task>` (setup, build, check, lint, install, clean) instead of direct gradlew/sdkmanager calls unless no task covers it.
- `mise run check` runs workflow lint, Android lint, the Konsist tests and the debug build. `mise run lint` runs Android lint alone.

## Architecture note
- Purity is strict everywhere, including UI: state changes go through pure reducers (`(State, Event) -> State`, MVI-style). Activities, ViewModels and Composables only wire events to reducers and services.

## Design system
- UI components come from `:designsystem` (tokens, then `atoms`, `molecules`, `organisms`). Screens in `:app` compose those only: no material3, and no hard-coded `Color`, `dp` or `sp`. Use `Iris.colors/typography/spacing/sizes`. Lint and the Konsist tests enforce this. Until the screens move over (PR 3 of the design system stack) the lint rules are disabled in `:app` and the Konsist check covers the not-yet-existing `app.iris.ui` package.
- New components: `I` prefix, in the package for their level. Lower levels never import higher ones. Give each a `<Name>States` `@Preview` + `@ShowkaseComposable` (or `@PreviewedBy("<Name>States")` when a preview can't call it directly, e.g. dialogs).
- Icons are hand-drawn vectors named `iris_ic_*` in `:designsystem`.
- Check with `mise run check` (builds, lint, Konsist) and `mise run screenshot:verify`. After an intended visual change, run `mise run screenshot:record` and commit the goldens. Browse components in a debug build: launch the "Iris catalog" launcher entry.
- Always add the screenshots from verification to the PR for reviewers.

## Git & Workflows

- All worktrees must be created in `.worktrees/` and match the branch name
- Always create worktrees for any editing task unless directed by the user otherwise
- Eagerly clean up local worktrees when they are merged, or you have finished working with them
- Push your work up to the remote often.
- Open PRs in draft first. Move them to ready for review when you are ready for them to be looked at for merge.
