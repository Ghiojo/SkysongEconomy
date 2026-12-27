# Wiki prices

The Skysong wiki shows every item's base value from the price database (`/skyeco ledger`). It never touches the
database: SkysongEconomy publishes the values as small JSON files to a public GitHub repository, and the wiki reads
those.

```
price_ledger (MySQL) -> SkysongEconomy -> prices/*.json on GitHub <- wiki
```

Publishing is **off by default** (`wiki-prices.yml`). Code: `wiki/` (Bukkit-free and tested) and
`bootstrap/WikiFeature` (the wiring).

## The files (the contract with the wiki)

The file names and their shape are the only thing the wiki depends on. **Tell Agustín before changing either.**

- One file per first character of the material id, in the configured folder (`prices/`): `a.json` to `z.json`,
  `0.json` to `9.json`, and `_.json` for ids that start with anything else. `copper_ore` is in `prices/c.json`.
- A flat JSON object from lower-case material id (spaces as `_`) to a plain number, alphabetical, one item per line,
  no indentation or spaces, so a file's history on GitHub shows which prices changed:

  ```json
  {
  "coal":2.5,
  "copper_ingot":8.7,
  "copper_ore":4
  }
  ```

- The number is what `ItemCatalog.baseValue` gives: the base value truncated to `prices.yml`'s decimals, written
  without trailing zeros and never in exponent form (`100`, not `1E+2`). Items whose value can't be worked out (it
  divides by zero, say) are left out.
- When a letter's last item is removed its file becomes `{}`. A letter that never had items has no file.
- Files over 1 MB are still sent, with a console warning: the wiki can't show a file near 2 MB.
- Only files named `<one character>.json` are ever written; anything else in the folder is left alone.

Built by `wiki/PriceFiles`.

## When it publishes

- **About a minute after the last price change.** Every `/skyeco ledger add` or `remove` (any `PriceDatabase`
  listener call) restarts the wait (`publish-delay-seconds`), so twenty commands in a row make one publish.
- **Once after start-up**, after the same wait, to catch up on changes made while the plugin was off.
- **At once** with `/skyeco wiki publish`.
- **Only changed files are sent.** GitHub lists each file's git blob sha; `wiki/GitBlobSha` works out the same for
  our content, so nothing has to be downloaded to compare.
- **Never when there are no prices.** If the database couldn't be read at start-up, the price database is empty;
  publishing that would wipe the wiki. So when no base value exists, or none can be worked out, nothing is sent and
  the console warns.

## How it works without lag

1. When the wait is over, a main-thread task copies the price database (`wiki/PriceSnapshot`). Expressions are
   immutable, so this is only a map copy, a few milliseconds even with tens of thousands of items.
2. The rest runs on one background thread, `SkysongEconomy wiki prices` (`wiki/ExecutorWorker`), one publish at a
   time: every value is worked out once (`prices/ItemValueResolver` remembers values and failures), the files are
   built, and GitHub is called.
3. `wiki/WikiPublisher` lists the folder, compares shas and writes each changed file with GitHub's contents API,
   one after another. Each write is its own commit, `Update prices: c.json`.

`wiki/PublishScheduler` owns the wait and the hand-over between the threads.

## When GitHub says no

| Answer | What happens |
| --- | --- |
| 404 on the listing | The folder doesn't exist yet: every file is new |
| 409, or 422 (a file changed since it was listed) | List again and carry on, once. A second time ends the publish |
| 401 | "the token is wrong or has expired"; fine-grained tokens expire |
| Anything else, or no answer | One console warning with the status and GitHub's `message` |

A failed publish is tried again at the next price change (or `/skyeco wiki publish`). It never stops the plugin or a
`/skyeco ledger` command, which has finished long before. The token and request headers are never logged or shown.
Requests time out after 10 seconds connecting and 30 seconds in all.

On shutdown the wait is cancelled and a publish in flight gets at most 3 seconds; what wasn't published goes out
after the next start-up.

## `wiki-prices.yml`

```yaml
enabled: false
repository: "Ghiojo/SkysongPriceData"
branch: "main"
folder: "prices"
publish-delay-seconds: 60
token: ""
```

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `false` | Whether prices are published |
| `repository` | `Ghiojo/SkysongPriceData` | The GitHub repository, as `owner/name` |
| `branch` | `main` | The branch the files are written to |
| `folder` | `prices` | The folder in the repository |
| `publish-delay-seconds` | `60` | Seconds after the last price change before publishing (1 or more) |
| `token` | empty | A GitHub token; the `SKYSONG_WIKI_TOKEN` environment variable wins over it when set |

Read by `wiki/WikiPriceSettings`. A malformed value, or `enabled: true` without a token, logs one error and keeps
publishing off; the rest of the plugin runs as usual.

### Making the token

GitHub > Settings > Developer settings > Personal access tokens > **Fine-grained tokens** > Generate new token:

- Resource owner: the repository's owner. Repository access: **Only select repositories**, the price repository.
- Permissions: **Contents: Read and write**. Nothing else.
- Pick an expiry and note it: when it expires, publishing fails with 401 until a new token is set.

Keep it only on the server: in `wiki-prices.yml`, or better in `SKYSONG_WIKI_TOKEN` so it isn't in a config file that
gets shared or backed up.

## `/skyeco wiki publish`

Permission `skysongeconomy.wiki.publish` (op). Publishes now and replies with how many files were sent and how many
were already up to date, that there are no prices, or what GitHub answered. A publish already running finishes
first. With publishing off it says so. Texts are under `wiki` in `messages.yml`.

## Checking it on the server

1. Set the token and `enabled: true`, restart. The console says where prices are published.
2. `/skyeco ledger add copper_ore 4`, wait a minute: the console logs `Wiki prices published`, and `prices/c.json` on
   GitHub has `"copper_ore":4`. The wiki follows within an hour or two.
3. `/skyeco wiki publish` right after says it is already up to date.
