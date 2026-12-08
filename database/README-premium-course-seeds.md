# Premium course seed workflow

## A2 Listening pilot — review gate

The Trần Quốc Anh A2 Listening pilot uses a dedicated batch at
`database/seed_batches/listening-a2-batch-1.json` and the standalone builder
`scripts/build_listening_a2_seed.py`. It is intentionally separate from the
realistic full-demo seed because that generator writes many unrelated users,
courses, and learning records.

Validate and render review SQL from `backend/`:

```powershell
python scripts/build_listening_a2_seed.py --validate-only
python scripts/build_listening_a2_seed.py
```

The SQL file is review-only. These commands do not connect to PostgreSQL and do
not upload audio. For local audio review, pass an isolated output directory:

```powershell
python scripts/build_listening_a2_seed.py --audio-output-dir database/realistic-content/generated-audio/listening-a2-pilot
```

Audio generation uses Edge TTS and writes local MP3 files only. The workflow
does not mutate `listening-manifest.json`, overwrite existing files, or call
Cloudinary. Review the JSON content, generated audio, and SQL before any
separate, explicit approval to apply to the dev database and upload the audio.
Never use this pilot workflow against production.
