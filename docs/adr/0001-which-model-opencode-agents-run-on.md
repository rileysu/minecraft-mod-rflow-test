# Which model OpenCode agents run on

Every rflow tier's OpenCode model is `opencode/seaglass-alpha-free`: the `opencode` provider, not OpenRouter, with no `#variant` suffix so the model's default variant applies. All three `tiers.<tier>.opencode` values in `models.json` (`fast`, `standard`, `deep`) are the same; `tiers.*.claude` is unchanged, and no `model` key is added to `opencode.json`. Chosen because the user requires OpenCode's own provider rather than OpenRouter, a free model, and one model for all OpenCode usage; retaining tiers costs nothing but keeps rflow's shape.

## Considered Options

- Keep per-tier OpenRouter Claude models (`openrouter/anthropic/claude-haiku-5.5` / `claude-sonnet-5.5` / `claude-opus-5.5`) — rejected per the user's directive and to drop the OpenRouter dependency.
- Append `#high` (or another variant) to select a reasoning variant — considered, rejected per the user's choice to leave the model's default variant.
- Give each tier a different OpenCode model — rejected; the point is one model for all OpenCode usage.
- Also replace `tiers.*.claude` or set `opencode.json` `model` — rejected; scope is the `opencode` keys only.

## Consequences

- `fast`, `standard`, `deep` no longer differ in OpenCode model choice.
- The `opencode` provider must be available and authenticated in OpenCode; OpenRouter is no longer used for OpenCode tiers.
