# Idea model

A signed-in founder picks an allowlisted model for the next steer. A later turn in the same chat can use a different model. The labels stay on the stored turns.

## Sub-features

- The dashboard heading is `What should we build from the questionnaires?` before the first send.
- The sidebar lists Evaluation criteria, Alignment finder, and Research pipeline under Docs. After the first send, Sources includes `Paul_Step_2_Alignment_Finder.md`, and opening it shows the alignment-finder source.
- The composer model control groups the ChatGPT allowlist by family. Each row shows that family and its codename on one line, and the control starts on `GPT-6.2 Astra`.
- The first turn is labeled `Model GPT-6.2 Astra`.
- That turn shows Grades as the idea name and one line each for Nick, Paul, and Zach. With the fixture reading, the name is `This reading is not proof that a customer`, each of those lines says he has not said he wants this, and a customers line says no customer has asked for it yet. There is no progress bar.
- Switching the control to `GPT-6.2 Sol` and sending a follow-up keeps one chat. The first turn stays `Model GPT-6.2 Astra` and the second is `Model GPT-6.2 Sol`.
- New chat, then reopening that chat from Recents, still shows both labels.

## How to get to it (user POV)

Sign in with `POST /e2e/login?email=ada@example.com`, then open `/dashboard`.

## Driving it with Playwright

```bash
PLAYWRIGHT_BASE_URL=http://127.0.0.1:8080 npx playwright test -g "feature: idea-model"
```

Run from `e2e/` after `sh e2e/scripts/launch.sh`.

## Gotchas

Fixture mode ignores the chosen id and returns the same reading text. The proof is the persisted label, including after the chat is reopened. `GPT-6.2 Sol` is not a match for `GPT-6.2 Astra`. The login heading proof stays in `feature: login`.
