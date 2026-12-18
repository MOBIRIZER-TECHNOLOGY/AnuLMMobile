# Language learning packs (English and Hindi, Classes 1-12)

The GPU PC writes the practice items. The Mac shows them in the app's language section. All the text is new and
written for AnuLM by a local model (qwen3:30b-a3b), so there is no textbook text. A second pass of the same model
checks every item and drops the wrong ones (details in `REVIEW_language_v1.md` on the PC). Source: `anulm_written`.

## Rows (one JSON object per line)

| field | always | what |
|---|---|---|
| `id` | yes | `lang1_<12 hex>`, stable |
| `class`, `class_id`, `class_ids` | yes | 1-12; `cbse-8`; `["cbse-8", "bseb-8"]` (the same topic holds for Bihar Board) |
| `subject` | yes | `english` or `hindi` |
| `lang` | yes | `en` or `hi`: the language of the question and answer |
| `topic_id` | yes | syllabus topic, e.g. `eng.08.02.06` (edtech/syllabus/classes.json; chapters 01 reading, 02 grammar, 03 writing) |
| `kind` | yes | `reading`, `grammar`, `writing`, `words`, `speaking` |
| `item_kind` | yes | `mcq`, `fill` (the question has `____`), `short` |
| `question`, `answer` | yes | for `mcq` the answer is exactly one of `options` |
| `options` | mcq | 4 distinct choices |
| `passage`, `passage_id`, `title` | reading | an original story, poem or unseen passage; items with the same `passage_id` share it |
| `why` | grammar, writing | grammar: the rule in one line. writing: 3-4 marking points separated by ` \| ` |
| `hint_hi` | some English items | the question in simple Hindi, for Hindi-medium children; never contains the answer |
| `word`, `meaning`, `other_lang` | words | Classes 1-3: the word, its meaning, the word in the other language |
| `src`, `generator` | yes | `anulm_written`, `qwen3:30b-a3b` |

## How the app can use them

- **Read and answer**: show `title` + `passage` once, then its items one by one. Read-aloud karaoke can read the passage.
- **Grammar practice**: MCQ and fill-in items. After an answer, show `why`.
- **Write**: show the task. The child writes on paper and the camera copy check reads it. Then show the model
  answer and the marking points from `why`.
- **Words** (Classes 1-3): a word card with `word`, `meaning`, `other_lang`, then the question.
- **Speak** (`speaking` items and any `short` English item): the child answers aloud, and pronunciation marks the words.
- **Hindi help**: in English items, a "हिंदी में समझो" button shows `hint_hi`.

## Where the files are

The data stays out of git, the same as the study packs. The PC builds `language_v1/train.jsonl` and puts it in the
class packs (docs/CLASS_PACKS.md) once it is reviewed. Until then, the PC can send a sample file for the UI.
`validation.jsonl` is held out for checking the model and is never shown as practice.
