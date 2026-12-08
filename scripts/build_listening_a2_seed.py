import argparse
import asyncio
import hashlib
import json
import re
import shutil
import subprocess
from pathlib import Path
from urllib.parse import urlparse


DEFAULT_BATCH = Path("database/seed_batches/listening-a2-batch-1.json")
DEFAULT_SQL = Path("database/seed_batches/listening-a2-batch-1.sql")
TARGET_TEACHER = "tran.quoc.anh@learne.local"
TARGET_COURSE = "A2 Listening: Everyday Conversations with Tran Quoc Anh"
TARGET_TOPIC = "Everyday Conversations"
TARGET_COURSE_ID = 240
TARGET_REVISION_ID = 41
DEFAULT_AUDIO_V2 = Path("database/seed_batches/listening-a2-batch-1-audio-v2.json")
DEFAULT_BATCH_TWO = Path("database/seed_batches/listening-a2-batch-2.json")
DEFAULT_AUDIO_V2_TWO = Path("database/seed_batches/listening-a2-batch-2-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_TWO = Path("database/realistic-content/generated-audio/listening-a2-travel-transport-v2")
DEFAULT_REVIEW_TWO = Path("database/seed_batches/listening-a2-batch-2-review.json")
DEFAULT_BATCH_THREE = Path("database/seed_batches/listening-a2-batch-3.json")
DEFAULT_AUDIO_V2_THREE = Path("database/seed_batches/listening-a2-batch-3-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_THREE = Path("database/realistic-content/generated-audio/listening-a2-shopping-services-v2")
DEFAULT_REVIEW_THREE = Path("database/seed_batches/listening-a2-batch-3-review.json")
DEFAULT_BATCH_FOUR = Path("database/seed_batches/listening-a2-batch-4.json")
DEFAULT_AUDIO_V2_FOUR = Path("database/seed_batches/listening-a2-batch-4-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_FOUR = Path("database/realistic-content/generated-audio/listening-a2-food-eating-out-v2")
DEFAULT_AUDIO_OUTPUT_FOUR = Path("database/realistic-content/generated-audio/listening-a2-food-eating-out-v2")
DEFAULT_REVIEW_FOUR = Path("database/seed_batches/listening-a2-batch-4-review.json")
DEFAULT_BATCH_FIVE = Path("database/seed_batches/listening-a2-batch-5.json")
DEFAULT_AUDIO_V2_FIVE = Path("database/seed_batches/listening-a2-batch-5-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_FIVE = Path("database/realistic-content/generated-audio/listening-a2-health-appointments-v2")
DEFAULT_REVIEW_FIVE = Path("database/seed_batches/listening-a2-batch-5-review.json")
DEFAULT_AUDIO_V2_SIX = Path("database/seed_batches/listening-a2-batch-6-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_SIX = Path("database/realistic-content/generated-audio/listening-a2-home-neighbourhood-v2")
DEFAULT_SQL_SIX = Path("database/seed_batches/listening-a2-batch-6-append.sql")
DEFAULT_REVIEW_SIX = Path("database/seed_batches/listening-a2-batch-6-review.json")
DEFAULT_AUDIO_V2_SEVEN = Path("database/seed_batches/listening-a2-batch-7-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_SEVEN = Path("database/realistic-content/generated-audio/listening-a2-weather-weekend-v2")
DEFAULT_SQL_SEVEN = Path("database/seed_batches/listening-a2-batch-7-append.sql")
DEFAULT_REVIEW_SEVEN = Path("database/seed_batches/listening-a2-batch-7-review.json")
DEFAULT_AUDIO_V2_EIGHT = Path("database/seed_batches/listening-a2-batch-8-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_EIGHT = Path("database/realistic-content/generated-audio/listening-a2-school-learning-v2")
DEFAULT_SQL_EIGHT = Path("database/seed_batches/listening-a2-batch-8-append.sql")
DEFAULT_REVIEW_EIGHT = Path("database/seed_batches/listening-a2-batch-8-review.json")
DEFAULT_AUDIO_V2_NINE = Path("database/seed_batches/listening-a2-batch-9-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_NINE = Path("database/realistic-content/generated-audio/listening-a2-work-routines-v2")
DEFAULT_SQL_NINE = Path("database/seed_batches/listening-a2-batch-9-append.sql")
DEFAULT_REVIEW_NINE = Path("database/seed_batches/listening-a2-batch-9-review.json")
DEFAULT_AUDIO_V2_TEN = Path("database/seed_batches/listening-a2-batch-10-audio-v2.json")
DEFAULT_AUDIO_OUTPUT_TEN = Path("database/realistic-content/generated-audio/listening-a2-groceries-v2")
DEFAULT_SQL_TEN = Path("database/seed_batches/listening-a2-batch-10-append.sql")
DEFAULT_REVIEW_TEN = Path("database/seed_batches/listening-a2-batch-10-review.json")


def _sql(value):
    return "'" + str(value).replace("'", "''") + "'"


def _dollar(value, label):
    digest = hashlib.sha256(value.encode("utf-8")).hexdigest()[:16]
    for suffix in range(100):
        tag = f"${label}_{digest}_{suffix}$"
        if tag not in value:
            return f"{tag}{value}{tag}"
    raise ValueError("could not construct safe SQL JSON delimiter")


def _validate_question(question):
    options = question.get("options", [])
    texts = [option.get("text", "") for option in options]
    correct = [option["text"] for option in options if option.get("isCorrect")]
    if len(options) != 4 or len(set(texts)) != 4 or len(correct) != 1:
        raise ValueError("each question must have four distinct options and one correct answer")
    if correct[0] != question.get("correctAnswer"):
        raise ValueError("correctAnswer must match the single correct option")


def validate_batch(data):
    course = data.get("course", {})
    expected = {
        "name": TARGET_COURSE,
        "teacherEmail": TARGET_TEACHER,
        "level": "A2",
        "type": "LISTENING",
        "status": "DRAFT",
        "pricingType": "PAID",
    }
    for key, value in expected.items():
        if course.get(key) != value:
            raise ValueError(f"course {key} must be {value}")
    topic_order = data.get("orderIndex")
    expected_topics = {
        1: ("everyday-conversations", "Everyday Conversations"),
        2: ("travel-and-transport", "Travel and Transport"),
        3: ("shopping-and-services", "Shopping and Services"),
        4: ("food-and-eating-out", "Food and Eating Out"),
        5: ("health-and-everyday-appointments", "Health and Everyday Appointments"),
        6: ("home-and-neighbourhood", "Home and Neighbourhood"),
        7: ("weather-and-weekend-plans", "Weather and Weekend Plans"),
        8: ("school-courses-and-learning", "School, Courses and Learning"),
        9: ("work-and-daily-routines", "Work and Daily Routines"),
        10: ("food-shopping-and-groceries", "Food Shopping and Groceries"),
    }
    if topic_order not in expected_topics or (data.get("topicId"), data.get("topicName")) != expected_topics[topic_order]:
        raise ValueError("batch topic identity/order is invalid")
    lessons = data.get("lessons", [])
    if len(lessons) != 4:
        raise ValueError("batch must contain exactly four lessons")
    for lesson in lessons:
        for key in ("title", "objective", "content", "examples", "commonErrors", "guidedPractice", "summary"):
            if not lesson.get(key):
                raise ValueError(f"lesson missing {key}")
        audio = lesson.get("audio", {})
        if not all(audio.get(key) for key in ("script", "voice", "fileName")):
            raise ValueError("each lesson requires an audio script, voice, and filename")
        if Path(audio["fileName"]).name != audio["fileName"] or not audio["fileName"].endswith(".mp3"):
            raise ValueError("audio filename must be a local MP3 basename")
        if len(lesson.get("questions", [])) != 10:
            raise ValueError("each lesson must contain exactly ten questions")
        for question in lesson["questions"]:
            _validate_question(question)
    if len({lesson["audio"]["fileName"] for lesson in lessons}) != 4:
        raise ValueError("audio filenames must be unique")
    return data


def load_batch(path):
    return validate_batch(json.loads(Path(path).read_text(encoding="utf-8")))


def validate_audio_v2(data, expected_lessons=None):
    items = data.get("items")
    if not isinstance(items, list) or len(items) != 4:
        raise ValueError("audio v2 manifest must contain exactly four items")
    seen_ids = set()
    for item in items:
        if not all(item.get(key) for key in ("lessonId", "fileName", "participants")):
            raise ValueError("audio v2 item missing lesson identity")
        if Path(item["fileName"]).name != item["fileName"] or not item["fileName"].endswith(".mp3"):
            raise ValueError("audio v2 filename must be an MP3 basename")
        if item["lessonId"] in seen_ids:
            raise ValueError("audio v2 lesson IDs must be unique")
        seen_ids.add(item["lessonId"])
        intro = item.get("intro", {})
        if not intro.get("text") or not intro.get("voice", "").endswith("GuyNeural"):
            raise ValueError("audio v2 requires a male narrator intro")
        turns = item.get("dialogue", [])
        if len(turns) < 2 or {turn.get("speaker") for turn in turns} != {"male", "female"}:
            raise ValueError("audio v2 dialogue requires male and female speakers")
        voices = {}
        for turn in turns:
            if not all(turn.get(key) for key in ("speaker", "name", "text", "voice")):
                raise ValueError("audio v2 dialogue turn missing speaker, name, voice, or text")
            if turn["speaker"] not in {"male", "female"}:
                raise ValueError("audio v2 dialogue speaker must be male or female")
            if re.match(r"^\s*[A-Za-z][A-Za-z '\-]*:\s+", turn["text"]):
                raise ValueError("speaker labels must not be spoken in dialogue")
            if turn["speaker"] in voices and voices[turn["speaker"]] != turn["voice"]:
                raise ValueError("voice mapping must remain stable per speaker")
            voices[turn["speaker"]] = turn["voice"]
        if voices["male"] == voices["female"]:
            raise ValueError("male and female speakers require distinct voices")
        if not all(name in intro["text"] for name in item["participants"]):
            raise ValueError("intro must name both participants")
        if not re.search(rf"{re.escape(turns[0]['name'])} speaks first", intro["text"], re.IGNORECASE):
            raise ValueError("intro must identify who speaks first")
        if item["fileName"].startswith("listen-a2-food-eating-out-") and (not (item.get("audioUrl") or "").startswith("https://") or not item.get("audioPublicId")):
            raise ValueError("uploaded topic four audio requires HTTPS URL and public ID")
    if len({item["fileName"] for item in items}) != 4:
        raise ValueError("audio v2 filenames must be unique")
    if len(items) == 4 and any(item["fileName"].startswith("listen-a2-shopping-services-") for item in items):
        if not all(item["fileName"].startswith("listen-a2-shopping-services-") and item["fileName"].endswith("-v2.mp3") for item in items):
            raise ValueError("topic three audio filenames must use unique versioned prefix")
        if not any(item["lessonId"] == "Choosing a present" for item in items):
            raise ValueError("topic three audio manifest identity is invalid")
    if len(items) == 4 and any(item["fileName"].startswith("listen-a2-food-eating-out-") for item in items):
        if not all(item["fileName"].startswith("listen-a2-food-eating-out-") and item["fileName"].endswith(("-v2.mp3", "-v3.mp3")) for item in items):
            raise ValueError("topic four audio filenames must use unique versioned prefix")
        if not any(item["lessonId"] == "Ordering at a coffee shop" for item in items):
            raise ValueError("topic four audio manifest identity is invalid")
    if len(items) == 4 and any(item["fileName"].startswith("listen-a2-health-appointments-") for item in items):
        if not all(item["fileName"].startswith("listen-a2-health-appointments-") and item["fileName"].endswith("-v2.mp3") for item in items):
            raise ValueError("topic five audio filenames must use unique versioned prefix")
        if not any(item["lessonId"] == "Booking a doctor's appointment" for item in items):
            raise ValueError("topic five audio manifest identity is invalid")
    topic_six_contexts = {
        "Describing rooms at home": "home",
        "Finding a familiar place nearby": "library",
        "Giving walking directions to the park": "park",
        "Talking about local facilities and neighbours": "neighbour",
    }
    is_topic_six = (
        expected_lessons and expected_lessons[0].get("title") == "Describing rooms at home"
    ) or any(item["fileName"].startswith("listen-a2-home-neighbourhood-") for item in items)
    if is_topic_six:
        if {item["lessonId"] for item in items} != set(topic_six_contexts):
            raise ValueError("topic six audio items must match the Home and Neighbourhood lessons")
        if not all(
            item["fileName"].startswith("listen-a2-home-neighbourhood-")
            and item["fileName"].endswith("-v2.mp3")
            for item in items
        ):
            raise ValueError("topic six audio filenames must use unique versioned prefix")
        for item in items:
            if topic_six_contexts[item["lessonId"]] not in item["intro"]["text"].lower():
                raise ValueError("topic six intro must state its scenario context")
    topic_seven_contexts = {
        "Understanding a simple weather forecast": "forecast",
        "Arranging a weekend meet-up": "weekend",
        "Changing an outdoor plan because of rain": "rain",
        "Talking about a recent weekend activity": "last weekend",
    }
    is_topic_seven = (
        expected_lessons and expected_lessons[0].get("title") == "Understanding a simple weather forecast"
    ) or any(item["fileName"].startswith("listen-a2-weather-weekend-") for item in items)
    if is_topic_seven:
        if {item["lessonId"] for item in items} != set(topic_seven_contexts):
            raise ValueError("topic seven audio items must match the Weather and Weekend Plans lessons")
        if not all(
            item["fileName"].startswith("listen-a2-weather-weekend-")
            and item["fileName"].endswith("-v2.mp3")
            for item in items
        ):
            raise ValueError("topic seven audio filenames must use unique versioned prefix")
        for item in items:
            if topic_seven_contexts[item["lessonId"]] not in item["intro"]["text"].lower():
                raise ValueError("topic seven intro must state its scenario context")
    topic_eight_contexts = {
        "Asking about the class day, time, and room": r"class|room",
        "Finding out what materials to bring": r"materials|bring",
        "Asking for repetition or a simple explanation": r"instruction|repeat|explain",
        "Talking about homework and the next class": r"homework|next class",
    }
    is_topic_eight = (
        expected_lessons and expected_lessons[0].get("title") == "Asking about the class day, time, and room"
    ) or any(item["fileName"].startswith("listen-a2-school-learning-") for item in items)
    if is_topic_eight:
        if {item["lessonId"] for item in items} != set(topic_eight_contexts):
            raise ValueError("topic eight audio items must match the School, Courses and Learning lessons")
        if not all(
            item["fileName"].startswith("listen-a2-school-learning-")
            and item["fileName"].endswith("-v2.mp3")
            for item in items
        ):
            raise ValueError("topic eight audio filenames must use unique versioned prefix")
        for item in items:
            if not re.search(topic_eight_contexts[item["lessonId"]], item["intro"]["text"], re.IGNORECASE):
                raise ValueError("topic eight intro must state its scenario context")
    topic_nine_contexts = {
        "Talking about a usual workday": r"usual workday|workday",
        "Asking for help with a routine task": r"routine task|morning list",
        "Changing a work shift": r"shift",
        "Getting help with a small work problem": r"printer paper|work problem",
    }
    is_topic_nine = (
        expected_lessons and expected_lessons[0].get("title") == "Talking about a usual workday"
    ) or any(item["fileName"].startswith("listen-a2-work-routines-") for item in items)
    if is_topic_nine:
        if {item["lessonId"] for item in items} != set(topic_nine_contexts):
            raise ValueError("topic nine audio items must match the Work and Daily Routines lessons")
        if not all(
            item["fileName"].startswith("listen-a2-work-routines-")
            and item["fileName"].endswith("-v2.mp3")
            for item in items
        ):
            raise ValueError("topic nine audio filenames must use unique versioned prefix")
        for item in items:
            if not re.search(topic_nine_contexts[item["lessonId"]], item["intro"]["text"], re.IGNORECASE):
                raise ValueError("topic nine intro must state its scenario context")
    topic_ten_contexts = {
        "Finding a familiar item in the grocery store": r"grocery store|grocery aisle|finding (?:an? )?item",
        "Choosing package sizes": r"package sizes|package amounts|milk and cereal",
        "Comparing grocery prices": r"grocery prices|food prices|prices",
        "Paying at the grocery checkout": r"grocery checkout|paying for groceries|checkout",
    }
    is_topic_ten = (
        expected_lessons and expected_lessons[0].get("title") == "Finding a familiar item in the grocery store"
    ) or any(item["fileName"].startswith("listen-a2-groceries-") for item in items)
    if is_topic_ten:
        if {item["lessonId"] for item in items} != set(topic_ten_contexts):
            raise ValueError("topic ten audio items must match the Food Shopping and Groceries lessons")
        if not all(
            item["fileName"].startswith("listen-a2-groceries-")
            and item["fileName"].endswith("-v2.mp3")
            for item in items
        ):
            raise ValueError("topic ten audio filenames must use unique versioned prefix")
        for item in items:
            if not re.search(topic_ten_contexts[item["lessonId"]], item["intro"]["text"], re.IGNORECASE):
                raise ValueError("topic ten intro must state its scenario context")
    if expected_lessons is not None and [item["lessonId"] for item in items] != [lesson["title"] for lesson in expected_lessons]:
        raise ValueError("audio v2 lesson order must match the approved batch")
    if expected_lessons and expected_lessons[0].get("title") == "Choosing a present":
        lesson_names = {lesson["title"] for lesson in expected_lessons}
        audio_names = {item["lessonId"] for item in items}
        if lesson_names != {"Choosing a present", "Returning an item", "Booking a hair appointment", "Asking about a service"} or audio_names != lesson_names:
            raise ValueError("topic three audio items must match the fixed Shopping and Services lessons")
    if expected_lessons and expected_lessons[0].get("title") == "Ordering at a coffee shop":
        lesson_names = {lesson["title"] for lesson in expected_lessons}
        audio_names = {item["lessonId"] for item in items}
        if lesson_names != {"Ordering at a coffee shop", "Changing a restaurant booking", "Choosing from a menu", "Talking about a meal"} or audio_names != lesson_names:
            raise ValueError("topic four audio items must match the fixed Food and Eating Out lessons")
    if expected_lessons and expected_lessons[0].get("title") == "Booking a doctor's appointment":
        lesson_names = {lesson["title"] for lesson in expected_lessons}
        audio_names = {item["lessonId"] for item in items}
        if len(lesson_names) != 4 or audio_names != lesson_names:
            raise ValueError("topic five audio items must match the approved Health and Everyday Appointments lessons")
    return data


def load_audio_v2(path):
    return validate_audio_v2(json.loads(Path(path).read_text(encoding="utf-8")))


async def synthesize_audio_v2_item(item, output_dir, tts_factory=None, concat_runner=None):
    validate_audio_v2_item(item, require_identity=False)
    output_path = audio_output_path(output_dir, item["fileName"])
    if tts_factory is None:
        import edge_tts
        tts_factory = edge_tts.Communicate
    if concat_runner is None:
        ffmpeg_path = shutil.which("ffmpeg")
        if not ffmpeg_path:
            try:
                import imageio_ffmpeg
                ffmpeg_path = imageio_ffmpeg.get_ffmpeg_exe()
            except ImportError as exc:
                raise RuntimeError("ffmpeg or imageio-ffmpeg is required to concatenate v2 audio segments") from exc
        concat_runner = lambda paths, target: _concatenate_mp3(paths, target, ffmpeg_path)
    segment_paths = []
    try:
        segments_dir = Path(output_dir) / ".segments" / Path(item["fileName"]).stem
        segments_dir.mkdir(parents=True, exist_ok=True)
        segments = [{"text": item["intro"]["text"], "voice": item["intro"]["voice"]}, *item["dialogue"]]
        for index, segment in enumerate(segments):
            segment_path = segments_dir / f"{index:02d}.mp3"
            for attempt in range(3):
                try:
                    communicate = tts_factory(segment["text"], segment["voice"])
                    await communicate.save(str(segment_path))
                    break
                except Exception as exc:
                    if getattr(exc, "status", None) != 429 or attempt == 2:
                        raise
                    await asyncio.sleep(2 ** (attempt + 1))
            segment_paths.append(segment_path)
        concat_runner(segment_paths, output_path)
        if not output_path.is_file() or output_path.stat().st_size == 0:
            raise RuntimeError("audio concatenation produced no output")
        return output_path
    except Exception:
        output_path.unlink(missing_ok=True)
        raise
    finally:
        for segment_path in segment_paths:
            segment_path.unlink(missing_ok=True)


def _concatenate_mp3(paths, target, ffmpeg_path):
    import tempfile
    list_path = Path(target).with_suffix(".concat.txt")
    try:
        list_path.write_text("\n".join(f"file '{Path(path).resolve().as_posix()}'" for path in paths), encoding="utf-8")
        subprocess.run(
            [ffmpeg_path, "-hide_banner", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(list_path), "-c", "copy", "-y", str(target)],
            check=True,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
    except subprocess.CalledProcessError as exc:
        raise RuntimeError(f"ffmpeg MP3 concatenation failed: {exc.stderr.decode(errors='replace')}") from exc
    finally:
        list_path.unlink(missing_ok=True)


def render_audio_v2_update_sql(metadata):
    items = metadata.get("items", [])
    if len(items) != 4 or len({item.get("lessonId") for item in items}) != 4:
        raise ValueError("audio update requires four unique lesson IDs")
    required_titles = [
        "Catching up with a friend",
        "Making plans for Saturday",
        "Asking for directions and clarification",
        "Solving a simple booking problem",
    ]
    by_title = {item.get("title"): item for item in items}
    if set(by_title) != set(required_titles):
        raise ValueError("audio update lesson titles do not match target course")
    for item in items:
        if urlparse(item.get("audioUrl", "")).scheme != "https" or not item.get("audioPublicId", "").strip():
            raise ValueError("audio update requires secure HTTPS URLs and public IDs")
    payload = json.dumps(items, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $audio_v2$
DECLARE
    v_items JSONB := {_dollar(payload, 'audio_v2_payload')}::jsonb;
    v_count INTEGER;
    v_item JSONB;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    IF NOT EXISTS (SELECT 1 FROM courses c JOIN users u ON u.id=c.teacher_id
        JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=240 AND cr.id=41 AND u.email='tran.quoc.anh@learne.local'
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.status='DRAFT' AND cr.pricing_type='PAID') THEN
        RAISE EXCEPTION 'target course/revision identity mismatch';
    END IF;
    SELECT count(*) INTO v_count FROM lessons l JOIN topics t ON t.id=l.topic_id
      WHERE t.course_id=240 AND l.title IN (
        'Catching up with a friend','Making plans for Saturday',
        'Asking for directions and clarification','Solving a simple booking problem');
    IF v_count <> 4 THEN RAISE EXCEPTION 'expected exactly four target live lessons'; END IF;
    SELECT count(*) INTO v_count FROM lesson_revisions lr
      JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
      JOIN course_revisions cr ON cr.id=tr.revision_id
      WHERE cr.id=41 AND lr.title IN (
        'Catching up with a friend','Making plans for Saturday',
        'Asking for directions and clarification','Solving a simple booking problem');
    IF v_count <> 4 THEN RAISE EXCEPTION 'expected exactly four target lesson revisions'; END IF;
    FOR v_item IN SELECT value FROM jsonb_array_elements(v_items) LOOP
        UPDATE lessons l SET audio_url=v_item->>'audioUrl', audio_public_id=v_item->>'audioPublicId'
        FROM topics t WHERE t.id=l.topic_id AND t.course_id=240 AND l.title=v_item->>'title';
        IF NOT FOUND THEN RAISE EXCEPTION 'target lesson not updated'; END IF;
        UPDATE lesson_revisions lr SET audio_url=v_item->>'audioUrl', audio_public_id=v_item->>'audioPublicId'
        FROM topic_revisions tr WHERE tr.id=lr.topic_revision_id AND tr.revision_id=41 AND lr.title=v_item->>'title';
        IF NOT FOUND THEN RAISE EXCEPTION 'target lesson revision not updated'; END IF;
    END LOOP;
END $audio_v2$;
COMMIT;
"""


def validate_audio_v2_item(item, require_identity=True):
    if require_identity and not all(item.get(key) for key in ("lessonId", "participants")):
        raise ValueError("audio v2 item missing lesson identity")
    if Path(item.get("fileName", "")).name != item.get("fileName") or not item.get("fileName", "").endswith(".mp3"):
        raise ValueError("audio v2 filename must be an MP3 basename")
    intro = item.get("intro", {})
    if not intro.get("text") or not intro.get("voice", "").endswith("GuyNeural"):
        raise ValueError("audio v2 requires a male narrator intro")
    turns = item.get("dialogue", [])
    if len(turns) < 2 or {turn.get("speaker") for turn in turns} != {"male", "female"}:
        raise ValueError("audio v2 dialogue requires male and female speakers")
    voices = {}
    for turn in turns:
        if not all(turn.get(key) for key in ("speaker", "name", "text", "voice")):
            raise ValueError("audio v2 dialogue turn missing speaker, name, voice, or text")
        if re.match(r"^\s*[A-Za-z][A-Za-z '\-]*:\s+", turn["text"]):
            raise ValueError("speaker labels must not be spoken in dialogue")
        if turn["speaker"] in voices and voices[turn["speaker"]] != turn["voice"]:
            raise ValueError("voice mapping must remain stable per speaker")
        voices[turn["speaker"]] = turn["voice"]
    if voices["male"] == voices["female"]:
        raise ValueError("male and female speakers require distinct voices")
    if require_identity and not all(name in intro["text"] for name in item["participants"]):
        raise ValueError("intro must name both participants")
    if not re.search(rf"{re.escape(turns[0]['name'])} speaks first", intro["text"], re.IGNORECASE):
        raise ValueError("intro must identify who speaks first")
    return item


def render_batch_sql(batch, audio_v2=None):
    validate_batch(batch)
    course_json = json.dumps(batch["course"], ensure_ascii=False, separators=(",", ":"))
    if batch.get("orderIndex") in (2, 3, 4, 5, 6, 7, 8, 9, 10):
        if audio_v2 is None:
            audio_v2 = load_audio_v2(
                {
                    2: DEFAULT_AUDIO_V2_TWO,
                    3: DEFAULT_AUDIO_V2_THREE,
                    4: DEFAULT_AUDIO_V2_FOUR,
                    5: DEFAULT_AUDIO_V2_FIVE,
                    6: DEFAULT_AUDIO_V2_SIX,
                    7: DEFAULT_AUDIO_V2_SEVEN,
                    8: DEFAULT_AUDIO_V2_EIGHT,
                    9: DEFAULT_AUDIO_V2_NINE,
                    10: DEFAULT_AUDIO_V2_TEN,
                }[batch["orderIndex"]]
            )
        validate_audio_v2(audio_v2, batch["lessons"])
    prepared_lessons = []
    for lesson in batch["lessons"]:
        enriched = dict(lesson)
        audio = lesson["audio"]
        transcript = " ".join(turn["text"] for item in audio_v2["items"] if item["lessonId"] == lesson["title"] for turn in item["dialogue"]) if batch.get("orderIndex") in (2, 3, 4, 5, 6, 7, 8, 9, 10) else audio["script"]
        enriched["content"] = (
            f"{lesson['content']}\n\nListening transcript: {transcript}\n\n"
            f"Examples: {'; '.join(lesson['examples'])}\n"
            f"Common errors: {'; '.join(lesson['commonErrors'])}\n"
            f"Guided practice: {lesson['guidedPractice']}\nSummary: {lesson['summary']}"
        )
        enriched["audio"] = dict(audio)
        if batch.get("orderIndex") in (2, 3, 4, 5, 6, 7, 8, 9, 10):
            audio_item = next(item for item in audio_v2["items"] if item["lessonId"] == lesson["title"])
            if batch.get("orderIndex") in (3, 4, 5, 6, 7, 8, 9, 10):
                enriched["audio"]["audioUrl"] = audio_item.get("audioUrl")
                enriched["audio"]["audioPublicId"] = audio_item.get("audioPublicId")
        prepared_lessons.append(enriched)
    topic_json = json.dumps(
        {key: batch[key] for key in ("topicId", "topicName", "topicDescription", "orderIndex")}
        | {"lessons": prepared_lessons},
        ensure_ascii=False,
        separators=(",", ":"),
    )
    if batch.get("orderIndex") == 2:
        return render_topic_two_sql(batch, topic_json)
    if batch.get("orderIndex") == 3:
        return render_topic_three_sql(batch, topic_json)
    if batch.get("orderIndex") == 4:
        return render_topic_four_sql(batch, topic_json)
    if batch.get("orderIndex") == 5:
        return render_topic_five_sql(batch, topic_json)
    if batch.get("orderIndex") == 6:
        return render_topic_six_sql(batch, topic_json)
    if batch.get("orderIndex") == 7:
        return render_topic_seven_sql(batch, topic_json)
    if batch.get("orderIndex") == 8:
        return render_topic_eight_sql(batch, topic_json)
    if batch.get("orderIndex") == 9:
        return render_topic_nine_sql(batch, topic_json)
    if batch.get("orderIndex") == 10:
        return render_topic_ten_sql(batch, topic_json)
    # Keep embedded payloads separate and deterministic; the DO block inserts only into the target draft course.
    return f"""BEGIN;
DO $listening_a2$
DECLARE
    v_course_id BIGINT;
    v_teacher_id BIGINT;
    v_revision_id BIGINT;
    v_course_count INTEGER;
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'listening_a2_topic')}::jsonb;
    v_course JSONB := {_dollar(course_json, 'listening_a2_course')}::jsonb;
    v_order INTEGER;
BEGIN
    SELECT id INTO v_teacher_id FROM users
    WHERE email = {_sql(TARGET_TEACHER)} AND role = 'TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL THEN RAISE EXCEPTION 'Target active teacher not found'; END IF;

    SELECT count(*) INTO v_course_count FROM courses c
    WHERE c.name = v_course->>'name' OR (c.teacher_id = v_teacher_id AND c.level = 'A2' AND c.type = 'LISTENING');
    IF v_course_count > 1 THEN RAISE EXCEPTION 'more than one matching course'; END IF;

    SELECT c.id INTO v_course_id FROM courses c
    WHERE c.teacher_id = v_teacher_id AND c.name = v_course->>'name';
    IF v_course_id IS NOT NULL AND EXISTS (
        SELECT 1 FROM courses c WHERE c.id=v_course_id AND
        (c.level <> 'A2' OR c.type <> 'LISTENING' OR c.status <> 'DRAFT' OR c.pricing_type <> 'PAID')
    ) THEN RAISE EXCEPTION 'Target course identity mismatch'; END IF;

    IF v_course_id IS NULL THEN
        IF EXISTS (SELECT 1 FROM courses WHERE teacher_id=v_teacher_id AND level='A2' AND type='LISTENING') THEN
            RAISE EXCEPTION 'Target course identity mismatch';
        END IF;
        INSERT INTO courses(teacher_id,name,description,type,level,order_index,status,pricing_type,price_status)
        VALUES(v_teacher_id,v_course->>'name',v_course->>'description','LISTENING','A2',
            COALESCE((SELECT max(order_index)+1 FROM courses WHERE teacher_id=v_teacher_id),1),'DRAFT','PAID','NONE')
        RETURNING id INTO v_course_id;
        INSERT INTO course_revisions(course_id,teacher_id,revision_number,status,name,description,type,level,order_index,pricing_type)
        VALUES(v_course_id,v_teacher_id,1,'DRAFT',v_course->>'name',v_course->>'description','LISTENING','A2',
            (SELECT order_index FROM courses WHERE id=v_course_id),'PAID')
        RETURNING id INTO v_revision_id;
    ELSE
        SELECT cr.id INTO v_revision_id FROM course_revisions cr
        WHERE cr.course_id=v_course_id AND cr.teacher_id=v_teacher_id
          AND cr.level='A2' AND cr.type='LISTENING' AND cr.status='DRAFT' AND cr.pricing_type='PAID'
        ORDER BY cr.revision_number DESC LIMIT 1;
    END IF;
    IF v_revision_id IS NULL THEN RAISE EXCEPTION 'Target DRAFT/PAID revision not found'; END IF;
    IF v_course_id IS NULL THEN RAISE EXCEPTION 'Exact target DRAFT/PAID A2 LISTENING course revision not found'; END IF;

    IF EXISTS (SELECT 1 FROM topics WHERE course_id = v_course_id AND name = v_payload->>'topicName') THEN
        RAISE NOTICE 'topic already exists; no rows inserted';
        RETURN;
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id = v_course_id) <> (v_payload->>'orderIndex')::integer - 1 THEN
        RAISE EXCEPTION 'Topic append order guard failed';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',(v_payload->>'orderIndex')::integer)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',(v_payload->>'orderIndex')::integer)
    RETURNING id INTO v_topic_revision_id;

    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id = v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT')
        RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false)
        RETURNING id INTO v_lesson_revision_id;

        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := (SELECT count(*) + 1 FROM questions WHERE lesson_id = v_lesson_id);
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT')
            RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10)
            RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true)
                RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2$;
COMMIT;
"""


def render_topic_two_sql(batch, topic_json=None):
    validate_batch(batch)
    if batch.get("orderIndex") != 2 or batch["topicId"] != "travel-and-transport":
        raise ValueError("append renderer only accepts Travel and Transport topic two")
    if topic_json is None:
        prepared = []
        for lesson in batch["lessons"]:
            row = dict(lesson)
            row["content"] = f"{lesson['content']}\n\nListening transcript: {lesson['audio']['script']}\n\nExamples: {'; '.join(lesson['examples'])}\nCommon errors: {'; '.join(lesson['commonErrors'])}\nGuided practice: {lesson['guidedPractice']}\nSummary: {lesson['summary']}"
            prepared.append(row)
        topic_json = json.dumps({key: batch[key] for key in ("topicId", "topicName", "topicDescription", "orderIndex")} | {"lessons": prepared}, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_two$
DECLARE
    v_teacher_id BIGINT;
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'travel_transport_payload')}::jsonb;
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF (SELECT count(*) FROM topics t JOIN topic_revisions tr ON tr.source_topic_id=t.id
        WHERE t.course_id=v_course_id AND t.order_index=1 AND tr.revision_id=v_revision_id
          AND tr.name='Everyday Conversations' AND tr.order_index=1) <> 1 THEN
        RAISE EXCEPTION 'topic one revision snapshot mismatch';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 1 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') THEN
        RAISE EXCEPTION 'expected topic one as sole existing topic';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=2 OR name='Travel and Transport')) THEN
        RAISE EXCEPTION 'topic two already exists';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index) VALUES(v_course_id,'Travel and Transport',v_payload->>'topicDescription',2) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index) VALUES(v_revision_id,v_topic_id,'Travel and Transport',v_payload->>'topicDescription',2) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        v_order := v_order + 1;
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active) VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index) VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_two$;
COMMIT;
"""


def render_topic_two_review(batch, audio_manifest, audio_dir, sql):
    validate_batch(batch)
    validate_audio_v2(audio_manifest, batch["lessons"])
    audio_dir = Path(audio_dir)
    audio_files = []
    for item in audio_manifest["items"]:
        path = audio_dir / item["fileName"]
        if not path.is_file() or path.stat().st_size == 0:
            raise ValueError(f"missing or empty local review audio: {item['fileName']}")
        audio_files.append({"fileName": item["fileName"], "bytes": path.stat().st_size, "localPath": str(path)})
    return {
        "courseId": TARGET_COURSE_ID,
        "revisionId": TARGET_REVISION_ID,
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "topicOrder": batch["orderIndex"],
        "lessonCount": len(batch["lessons"]),
        "questionCount": sum(len(lesson["questions"]) for lesson in batch["lessons"]),
        "lessons": [{"title": lesson["title"], "questionCount": len(lesson["questions"]), "audioFile": lesson["audio"]["fileName"]} for lesson in batch["lessons"]],
        "audioFiles": audio_files,
        "audioUploaded": all((item.get("audioUrl") or "").startswith("https://") and item.get("audioPublicId") for item in audio_manifest["items"]) if batch.get("orderIndex") == 4 else False,
        "sqlApplied": False,
        "sqlBytes": len(sql.encode("utf-8")),
        "status": "REVIEW_ONLY",
    }


def render_topic_four_review(batch, audio_manifest, audio_dir, sql):
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql)
    review["topicOrder"] = 4
    review["audioUploaded"] = all((item.get("audioUrl") or "").startswith("https://") and item.get("audioPublicId") for item in audio_manifest["items"])
    review["sqlApplied"] = False
    return review


def render_topic_five_review(batch, audio_manifest, audio_dir, sql):
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql)
    review["topicOrder"] = 5
    review["audioUploaded"] = all((item.get("audioUrl") or "").startswith("https://") and item.get("audioPublicId") for item in audio_manifest["items"])
    review["sqlApplied"] = False
    return review


def render_topic_six_review(batch, audio_manifest, audio_dir, sql=None):
    if batch.get("orderIndex") != 6 or batch.get("topicId") != "home-and-neighbourhood":
        raise ValueError("review renderer only accepts Home and Neighbourhood topic six")
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql or "")
    review["topicOrder"] = 6
    public_ids = [item.get("audioPublicId") for item in audio_manifest["items"]]
    review["audioUploaded"] = len(set(public_ids)) == len(public_ids) and all(
        urlparse(item.get("audioUrl") or "").scheme == "https"
        and bool(urlparse(item.get("audioUrl") or "").netloc)
        and bool(item.get("audioPublicId"))
        for item in audio_manifest["items"]
    )
    review["sqlApplied"] = False
    review["sqlGenerated"] = bool(sql)
    review["approvalRequired"] = not review["audioUploaded"]
    review["status"] = "REVIEW_ONLY" if review["audioUploaded"] else "AWAITING_APPROVAL"
    return review


def render_topic_seven_review(batch, audio_manifest, audio_dir, sql=None):
    if batch.get("orderIndex") != 7 or batch.get("topicId") != "weather-and-weekend-plans":
        raise ValueError("review renderer only accepts Weather and Weekend Plans topic seven")
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql or "")
    review["topicOrder"] = 7
    public_ids = [item.get("audioPublicId") for item in audio_manifest["items"]]
    review["audioUploaded"] = len(set(public_ids)) == len(public_ids) and all(
        urlparse(item.get("audioUrl") or "").scheme == "https"
        and bool(urlparse(item.get("audioUrl") or "").netloc)
        and bool(item.get("audioPublicId"))
        for item in audio_manifest["items"]
    )
    review["sqlApplied"] = False
    review["sqlGenerated"] = bool(sql)
    review["approvalRequired"] = not (review["audioUploaded"] and review["sqlGenerated"])
    review["status"] = "REVIEW_ONLY" if not review["approvalRequired"] else "AWAITING_APPROVAL"
    return review


def render_topic_eight_review(batch, audio_manifest, audio_dir, sql=None):
    if batch.get("orderIndex") != 8 or batch.get("topicId") != "school-courses-and-learning":
        raise ValueError("review renderer only accepts School, Courses and Learning topic eight")
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql or "")
    review["topicOrder"] = 8
    public_ids = [item.get("audioPublicId") for item in audio_manifest["items"]]
    review["audioUploaded"] = len(set(public_ids)) == len(public_ids) and all(
        urlparse(item.get("audioUrl") or "").scheme == "https"
        and bool(urlparse(item.get("audioUrl") or "").netloc)
        and bool(item.get("audioPublicId"))
        for item in audio_manifest["items"]
    )
    review["sqlApplied"] = False
    review["sqlGenerated"] = bool(sql)
    review["approvalRequired"] = not (review["audioUploaded"] and review["sqlGenerated"])
    review["status"] = "REVIEW_ONLY" if not review["approvalRequired"] else "AWAITING_APPROVAL"
    return review


def render_topic_nine_review(batch, audio_manifest, audio_dir, sql=None):
    if batch.get("orderIndex") != 9 or batch.get("topicId") != "work-and-daily-routines":
        raise ValueError("review renderer only accepts Work and Daily Routines topic nine")
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql or "")
    review["topicOrder"] = 9
    public_ids = [item.get("audioPublicId") for item in audio_manifest["items"]]
    review["audioUploaded"] = len(set(public_ids)) == len(public_ids) and all(
        urlparse(item.get("audioUrl") or "").scheme == "https"
        and bool(urlparse(item.get("audioUrl") or "").netloc)
        and bool(item.get("audioPublicId"))
        for item in audio_manifest["items"]
    )
    review["sqlApplied"] = False
    review["sqlGenerated"] = bool(sql)
    review["approvalRequired"] = not (review["audioUploaded"] and review["sqlGenerated"])
    review["status"] = "REVIEW_ONLY" if not review["approvalRequired"] else "AWAITING_APPROVAL"
    return review


def render_topic_ten_review(batch, audio_manifest, audio_dir, sql=None):
    if batch.get("orderIndex") != 10 or batch.get("topicId") != "food-shopping-and-groceries":
        raise ValueError("review renderer only accepts Food Shopping and Groceries topic ten")
    review = render_topic_two_review(batch, audio_manifest, audio_dir, sql or "")
    review["topicOrder"] = 10
    public_ids = [item.get("audioPublicId") for item in audio_manifest["items"]]
    review["audioUploaded"] = len(set(public_ids)) == len(public_ids) and all(
        urlparse(item.get("audioUrl") or "").scheme == "https"
        and bool(urlparse(item.get("audioUrl") or "").netloc)
        and bool(item.get("audioPublicId"))
        for item in audio_manifest["items"]
    )
    review["sqlApplied"] = False
    review["sqlGenerated"] = bool(sql)
    review["approvalRequired"] = not (review["audioUploaded"] and review["sqlGenerated"])
    review["status"] = "REVIEW_ONLY" if not review["approvalRequired"] else "AWAITING_APPROVAL"
    return review


def render_topic_three_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 3 or batch["topicId"] != "shopping-and-services":
        raise ValueError("append renderer only accepts Shopping and Services topic three")
    payload = json.loads(topic_json)
    for lesson in payload["lessons"]:
        lesson["content"] = lesson["content"].replace("'", "''")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_three$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'shopping_services_payload')}::jsonb;
    v_topic_order INTEGER := 3;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 2 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport') THEN
        RAISE EXCEPTION 'expected exactly topics one and two before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND
          ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
           (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport'))) <> 2 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Shopping and Services')) THEN
        RAISE EXCEPTION 'topic three already exists';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,'Shopping and Services',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,'Shopping and Services',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_three$;
COMMIT;
"""


def render_topic_four_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 4 or batch["topicId"] != "food-and-eating-out":
        raise ValueError("append renderer only accepts Food and Eating Out topic four")
    payload = json.loads(topic_json)
    for lesson in payload["lessons"]:
        lesson["content"] = lesson["content"].replace("'", "''")
        if not (lesson.get("audio", {}).get("audioUrl") or "").startswith("https://") or not lesson.get("audio", {}).get("audioPublicId"):
            raise ValueError("topic four lessons require uploaded HTTPS audio metadata")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_four$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'food_eating_out_payload')}::jsonb;
    v_topic_order INTEGER := 4;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 3 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services') THEN
        RAISE EXCEPTION 'expected exactly topics one through three before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND
          ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
           (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport') OR
           (t.order_index=3 AND tr.order_index=3 AND tr.name='Shopping and Services'))) <> 3 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Food and Eating Out')) THEN
        RAISE EXCEPTION 'topic four already exists';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,'Food and Eating Out',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,'Food and Eating Out',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_four$;
COMMIT;
"""


def render_topic_five_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 5 or batch["topicId"] != "health-and-everyday-appointments":
        raise ValueError("append renderer only accepts Health and Everyday Appointments topic five")
    payload = json.loads(topic_json)
    for lesson in payload["lessons"]:
        if not (lesson.get("audio", {}).get("audioUrl") or "").startswith("https://") or not lesson.get("audio", {}).get("audioPublicId"):
            raise ValueError("topic five lessons require uploaded HTTPS audio metadata")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_five$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'health_appointments_payload')}::jsonb;
    v_topic_order INTEGER := 5;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 4 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=4 AND name='Food and Eating Out') THEN
        RAISE EXCEPTION 'expected exactly topics one through four before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND ((t.order_index=1 AND tr.name='Everyday Conversations') OR
               (t.order_index=2 AND tr.name='Travel and Transport') OR
               (t.order_index=3 AND tr.name='Shopping and Services') OR
               (t.order_index=4 AND tr.name='Food and Eating Out'))) <> 4 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Health and Everyday Appointments')) THEN
        RAISE EXCEPTION 'topic five already exists';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_five$;
COMMIT;
"""


def render_topic_six_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 6 or batch["topicId"] != "home-and-neighbourhood":
        raise ValueError("append renderer only accepts Home and Neighbourhood topic six")
    payload = json.loads(topic_json)
    expected_identity = {
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "orderIndex": 6,
    }
    if any(payload.get(key) != value for key, value in expected_identity.items()):
        raise ValueError("topic six payload identity does not match the approved batch")
    public_ids = []
    for lesson in payload["lessons"]:
        audio = lesson.get("audio", {})
        audio_url = audio.get("audioUrl") or ""
        parsed_url = urlparse(audio_url)
        public_id = audio.get("audioPublicId")
        if parsed_url.scheme != "https" or not parsed_url.netloc or not isinstance(public_id, str) or not public_id.strip():
            raise ValueError("topic six lessons require uploaded HTTPS audio metadata")
        public_ids.append(public_id)
    if len(set(public_ids)) != len(public_ids):
        raise ValueError("topic six audio public IDs must be unique")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_six$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'home_neighbourhood_payload')}::jsonb;
    v_topic_order INTEGER := 6;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Home and Neighbourhood')) THEN
        RAISE EXCEPTION 'topic six already exists';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 5 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=4 AND name='Food and Eating Out') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=5 AND name='Health and Everyday Appointments') THEN
        RAISE EXCEPTION 'expected exactly topics one through five before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 5 OR
       (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
               (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport') OR
               (t.order_index=3 AND tr.order_index=3 AND tr.name='Shopping and Services') OR
               (t.order_index=4 AND tr.order_index=4 AND tr.name='Food and Eating Out') OR
               (t.order_index=5 AND tr.order_index=5 AND tr.name='Health and Everyday Appointments'))) <> 5 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*)-1 FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_six$;
COMMIT;
"""


def render_topic_seven_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 7 or batch["topicId"] != "weather-and-weekend-plans":
        raise ValueError("append renderer only accepts Weather and Weekend Plans topic seven")
    payload = json.loads(topic_json)
    expected_identity = {
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "topicDescription": batch["topicDescription"],
        "orderIndex": 7,
    }
    if any(payload.get(key) != value for key, value in expected_identity.items()):
        raise ValueError("topic seven payload identity does not match the approved batch")
    lessons = payload.get("lessons")
    if not isinstance(lessons, list) or len(lessons) != len(batch["lessons"]):
        raise ValueError("topic seven payload lessons must match the approved batch lessons")
    public_ids = []
    for source_lesson, lesson in zip(batch["lessons"], lessons):
        if (
            lesson.get("title") != source_lesson["title"]
            or lesson.get("objective") != source_lesson["objective"]
            or not lesson.get("content", "").startswith(source_lesson["content"])
            or lesson.get("questions") != source_lesson["questions"]
            or lesson.get("audio", {}).get("fileName") != source_lesson["audio"]["fileName"]
        ):
            raise ValueError("topic seven payload lessons must match the approved batch lessons")
        audio = lesson.get("audio", {})
        audio_url = audio.get("audioUrl") or ""
        parsed_url = urlparse(audio_url)
        public_id = audio.get("audioPublicId")
        if parsed_url.scheme != "https" or not parsed_url.netloc or not isinstance(public_id, str) or not public_id.strip():
            raise ValueError("topic seven lessons require uploaded HTTPS audio metadata")
        public_ids.append(public_id)
    if len(set(public_ids)) != len(public_ids):
        raise ValueError("topic seven audio public IDs must be unique")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_seven$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'weather_weekend_payload')}::jsonb;
    v_topic_order INTEGER := 7;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Weather and Weekend Plans')) THEN
        RAISE EXCEPTION 'topic seven already exists';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 6 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=4 AND name='Food and Eating Out') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=5 AND name='Health and Everyday Appointments') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=6 AND name='Home and Neighbourhood') THEN
        RAISE EXCEPTION 'expected exactly topics one through six before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 6 OR
       (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
               (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport') OR
               (t.order_index=3 AND tr.order_index=3 AND tr.name='Shopping and Services') OR
               (t.order_index=4 AND tr.order_index=4 AND tr.name='Food and Eating Out') OR
               (t.order_index=5 AND tr.order_index=5 AND tr.name='Health and Everyday Appointments') OR
               (t.order_index=6 AND tr.order_index=6 AND tr.name='Home and Neighbourhood'))) <> 6 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_seven$;
COMMIT;
"""


def render_topic_eight_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 8 or batch["topicId"] != "school-courses-and-learning":
        raise ValueError("append renderer only accepts School, Courses and Learning topic eight")
    payload = json.loads(topic_json)
    expected_identity = {
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "topicDescription": batch["topicDescription"],
        "orderIndex": 8,
    }
    if any(payload.get(key) != value for key, value in expected_identity.items()):
        raise ValueError("topic eight payload identity does not match the approved batch")
    lessons = payload.get("lessons")
    if not isinstance(lessons, list) or len(lessons) != len(batch["lessons"]):
        raise ValueError("topic eight payload lessons must match the approved batch lessons")
    public_ids = []
    for source_lesson, lesson in zip(batch["lessons"], lessons):
        if (
            lesson.get("title") != source_lesson["title"]
            or lesson.get("objective") != source_lesson["objective"]
            or not lesson.get("content", "").startswith(source_lesson["content"])
            or lesson.get("questions") != source_lesson["questions"]
            or lesson.get("audio", {}).get("fileName") != source_lesson["audio"]["fileName"]
        ):
            raise ValueError("topic eight payload lessons must match the approved batch lessons")
        audio = lesson.get("audio", {})
        audio_url = audio.get("audioUrl") or ""
        parsed_url = urlparse(audio_url)
        public_id = audio.get("audioPublicId")
        if parsed_url.scheme != "https" or not parsed_url.netloc or not isinstance(public_id, str) or not public_id.strip():
            raise ValueError("topic eight lessons require uploaded HTTPS audio metadata")
        public_ids.append(public_id)
    if len(set(public_ids)) != len(public_ids):
        raise ValueError("topic eight audio public IDs must be unique")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_eight$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'school_learning_payload')}::jsonb;
    v_topic_order INTEGER := 8;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='School, Courses and Learning')) THEN
        RAISE EXCEPTION 'topic eight already exists';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 7 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations' AND description='Understand familiar conversations, make plans, ask for clarification, and handle simple everyday problems.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport' AND description='Understand everyday public transport information, tickets, timetable changes, and simple travel delays.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services' AND description='Understand simple shopping conversations and ask for information about local services.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=4 AND name='Food and Eating Out' AND description='Understand simple conversations about ordering food, restaurant bookings, menu choices, and meals.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=5 AND name='Health and Everyday Appointments' AND description='Understand simple conversations about appointments, common symptoms, pharmacy questions, and opening hours.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=6 AND name='Home and Neighbourhood' AND description='Understand simple conversations about rooms at home, familiar nearby places, walking directions, and local facilities.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=7 AND name='Weather and Weekend Plans' AND description='Understand simple weather forecasts, clothing choices, weekend arrangements, weather-related changes, and recent activities.') THEN
        RAISE EXCEPTION 'expected exactly topics one through seven before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 7 OR
       (SELECT count(*) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND tr.description IS NOT DISTINCT FROM t.description
          AND ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
               (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport') OR
               (t.order_index=3 AND tr.order_index=3 AND tr.name='Shopping and Services') OR
               (t.order_index=4 AND tr.order_index=4 AND tr.name='Food and Eating Out') OR
               (t.order_index=5 AND tr.order_index=5 AND tr.name='Health and Everyday Appointments') OR
               (t.order_index=6 AND tr.order_index=6 AND tr.name='Home and Neighbourhood') OR
               (t.order_index=7 AND tr.order_index=7 AND tr.name='Weather and Weekend Plans'))) <> 7 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_eight$;
COMMIT;
"""


def render_topic_nine_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 9 or batch["topicId"] != "work-and-daily-routines":
        raise ValueError("append renderer only accepts Work and Daily Routines topic nine")
    payload = json.loads(topic_json)
    expected_identity = {
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "topicDescription": batch["topicDescription"],
        "orderIndex": 9,
    }
    if any(payload.get(key) != value for key, value in expected_identity.items()):
        raise ValueError("topic nine payload identity does not match the approved batch")
    lessons = payload.get("lessons")
    if not isinstance(lessons, list) or len(lessons) != len(batch["lessons"]):
        raise ValueError("topic nine payload lessons must match the approved batch lessons")
    public_ids = []
    for source_lesson, lesson in zip(batch["lessons"], lessons):
        if (
            lesson.get("title") != source_lesson["title"]
            or lesson.get("objective") != source_lesson["objective"]
            or not lesson.get("content", "").startswith(source_lesson["content"])
            or lesson.get("questions") != source_lesson["questions"]
            or lesson.get("audio", {}).get("fileName") != source_lesson["audio"]["fileName"]
        ):
            raise ValueError("topic nine payload lessons must match the approved batch lessons")
        audio = lesson.get("audio", {})
        audio_url = audio.get("audioUrl") or ""
        parsed_url = urlparse(audio_url)
        public_id = audio.get("audioPublicId")
        if parsed_url.scheme != "https" or not parsed_url.netloc or not isinstance(public_id, str) or not public_id.strip():
            raise ValueError("topic nine lessons require uploaded HTTPS audio metadata")
        public_ids.append(public_id)
    if len(set(public_ids)) != len(public_ids):
        raise ValueError("topic nine audio public IDs must be unique")
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_nine$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'work_routines_payload')}::jsonb;
    v_topic_order INTEGER := 9;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Work and Daily Routines')) THEN
        RAISE EXCEPTION 'topic nine already exists';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 8 OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=1 AND name='Everyday Conversations' AND description='Understand familiar conversations, make plans, ask for clarification, and handle simple everyday problems.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=2 AND name='Travel and Transport' AND description='Understand everyday public transport information, tickets, timetable changes, and simple travel delays.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=3 AND name='Shopping and Services' AND description='Understand simple shopping conversations and ask for information about local services.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=4 AND name='Food and Eating Out' AND description='Understand simple conversations about ordering food, restaurant bookings, menu choices, and meals.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=5 AND name='Health and Everyday Appointments' AND description='Understand simple conversations about appointments, common symptoms, pharmacy questions, and opening hours.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=6 AND name='Home and Neighbourhood' AND description='Understand simple conversations about rooms at home, familiar nearby places, walking directions, and local facilities.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=7 AND name='Weather and Weekend Plans' AND description='Understand simple weather forecasts, clothing choices, weekend arrangements, weather-related changes, and recent activities.') OR
       NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index=8 AND name='School, Courses and Learning' AND description='Understand simple class times and rooms, materials to bring, classroom instructions, homework, and the next lesson.') THEN
        RAISE EXCEPTION 'expected exactly topics one through eight before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 8 OR
       (SELECT count(DISTINCT t.id) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND tr.description IS NOT DISTINCT FROM t.description
          AND ((t.order_index=1 AND tr.order_index=1 AND tr.name='Everyday Conversations') OR
               (t.order_index=2 AND tr.order_index=2 AND tr.name='Travel and Transport') OR
               (t.order_index=3 AND tr.order_index=3 AND tr.name='Shopping and Services') OR
               (t.order_index=4 AND tr.order_index=4 AND tr.name='Food and Eating Out') OR
               (t.order_index=5 AND tr.order_index=5 AND tr.name='Health and Everyday Appointments') OR
               (t.order_index=6 AND tr.order_index=6 AND tr.name='Home and Neighbourhood') OR
               (t.order_index=7 AND tr.order_index=7 AND tr.name='Weather and Weekend Plans') OR
               (t.order_index=8 AND tr.order_index=8 AND tr.name='School, Courses and Learning'))) <> 8 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_nine$;
COMMIT;
"""


def render_topic_ten_sql(batch, topic_json):
    validate_batch(batch)
    if batch.get("orderIndex") != 10 or batch["topicId"] != "food-shopping-and-groceries":
        raise ValueError("append renderer only accepts Food Shopping and Groceries topic ten")
    payload = json.loads(topic_json)
    expected_identity = {
        "topicId": batch["topicId"],
        "topicName": batch["topicName"],
        "topicDescription": batch["topicDescription"],
        "orderIndex": 10,
    }
    if any(payload.get(key) != value for key, value in expected_identity.items()):
        raise ValueError("topic ten payload identity does not match the approved batch")
    lessons = payload.get("lessons")
    if not isinstance(lessons, list) or len(lessons) != len(batch["lessons"]):
        raise ValueError("topic ten payload lessons must match the approved batch lessons")
    public_ids = []
    for source_lesson, lesson in zip(batch["lessons"], lessons):
        if (
            lesson.get("title") != source_lesson["title"]
            or lesson.get("objective") != source_lesson["objective"]
            or not lesson.get("content", "").startswith(source_lesson["content"])
            or lesson.get("questions") != source_lesson["questions"]
            or lesson.get("audio", {}).get("fileName") != source_lesson["audio"]["fileName"]
        ):
            raise ValueError("topic ten payload lessons must match the approved batch lessons")
        audio = lesson.get("audio", {})
        audio_url = audio.get("audioUrl") or ""
        parsed_url = urlparse(audio_url)
        public_id = audio.get("audioPublicId")
        if parsed_url.scheme != "https" or not parsed_url.netloc or not isinstance(public_id, str) or not public_id.strip():
            raise ValueError("topic ten lessons require uploaded HTTPS audio metadata")
        public_ids.append(public_id)
    if len(set(public_ids)) != len(public_ids):
        raise ValueError("topic ten audio public IDs must be unique")

    prior_topics = (
        (1, "Everyday Conversations", "Understand familiar conversations, make plans, ask for clarification, and handle simple everyday problems."),
        (2, "Travel and Transport", "Understand everyday public transport information, tickets, timetable changes, and simple travel delays."),
        (3, "Shopping and Services", "Understand simple shopping conversations and ask for information about local services."),
        (4, "Food and Eating Out", "Understand simple conversations about ordering food, restaurant bookings, menu choices, and meals."),
        (5, "Health and Everyday Appointments", "Understand simple conversations about appointments, common symptoms, pharmacy questions, and opening hours."),
        (6, "Home and Neighbourhood", "Understand simple conversations about rooms at home, familiar nearby places, walking directions, and local facilities."),
        (7, "Weather and Weekend Plans", "Understand simple weather forecasts, clothing choices, weekend arrangements, weather-related changes, and recent activities."),
        (8, "School, Courses and Learning", "Understand simple class times and rooms, materials to bring, classroom instructions, homework, and the next lesson."),
        (9, "Work and Daily Routines", "Understand simple workplace routines, common tasks, shift times, and how to ask a colleague for help."),
    )
    topic_guards = " OR\n       ".join(
        f"NOT EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND order_index={order} AND name={_sql(name)} AND description={_sql(description)})"
        for order, name, description in prior_topics
    )
    snapshot_guards = " OR\n               ".join(
        f"(t.order_index={order} AND tr.order_index={order} AND tr.name={_sql(name)})"
        for order, name, _ in prior_topics
    )
    topic_json = json.dumps(payload, ensure_ascii=False, separators=(",", ":"))
    return f"""BEGIN;
DO $listening_a2_topic_ten$
DECLARE
    v_teacher_id BIGINT;
    v_course_id BIGINT := {TARGET_COURSE_ID};
    v_revision_id BIGINT := {TARGET_REVISION_ID};
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_option JSONB;
    v_lesson JSONB;
    v_question JSONB;
    v_payload JSONB := {_dollar(topic_json, 'grocery_topic_payload')}::jsonb;
    v_topic_order INTEGER := 10;
    v_order INTEGER;
BEGIN
    IF current_database() <> 'learne' THEN RAISE EXCEPTION 'unexpected database'; END IF;
    PERFORM 1 FROM courses WHERE id=v_course_id FOR UPDATE;
    SELECT id INTO v_teacher_id FROM users WHERE email={_sql(TARGET_TEACHER)} AND role='TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_id IS NULL OR NOT EXISTS (
        SELECT 1 FROM courses c JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id AND c.name={_sql(TARGET_COURSE)}
          AND c.level='A2' AND c.type='LISTENING' AND c.status='DRAFT' AND c.pricing_type='PAID'
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id AND cr.status='DRAFT'
          AND cr.pricing_type='PAID' AND cr.type='LISTENING' AND cr.level='A2') THEN
        RAISE EXCEPTION 'exact target course/revision identity mismatch';
    END IF;
    IF (SELECT count(*) FROM course_revisions WHERE course_id=v_course_id AND status='DRAFT' AND pricing_type='PAID') <> 1 THEN
        RAISE EXCEPTION 'target course must have exactly one DRAFT/PAID revision';
    END IF;
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id AND (order_index=v_topic_order OR name='Food Shopping and Groceries')) THEN
        RAISE EXCEPTION 'topic ten already exists';
    END IF;
    IF (SELECT count(*) FROM topics WHERE course_id=v_course_id) <> 9 OR
       {topic_guards} THEN
        RAISE EXCEPTION 'expected exactly topics one through nine before append';
    END IF;
    IF (SELECT count(*) FROM topic_revisions WHERE revision_id=v_revision_id) <> 9 OR
       (SELECT count(DISTINCT t.id) FROM topic_revisions tr JOIN topics t ON t.id=tr.source_topic_id
        WHERE t.course_id=v_course_id AND tr.revision_id=v_revision_id AND tr.order_index=t.order_index
          AND tr.description IS NOT DISTINCT FROM t.description
          AND ({snapshot_guards})) <> 9 THEN
        RAISE EXCEPTION 'prior topic revision snapshots mismatch';
    END IF;
    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',v_payload->>'topicDescription',v_topic_order) RETURNING id INTO v_topic_revision_id;
    FOR v_lesson IN SELECT value FROM jsonb_array_elements(v_payload->'lessons') LOOP
        v_order := (SELECT count(*) + 1 FROM lessons WHERE topic_id=v_topic_id);
        INSERT INTO lessons(topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test,status)
        VALUES(v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false,'DRAFT') RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,order_index,xp_reward,is_placement_test)
        VALUES(v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'objective',v_lesson->>'content','LISTENING',v_lesson->'audio'->>'audioUrl',v_lesson->'audio'->>'audioPublicId',v_order,0,false) RETURNING id INTO v_lesson_revision_id;
        v_order := 0;
        FOR v_question IN SELECT value FROM jsonb_array_elements(v_lesson->'questions') LOOP
            v_order := v_order + 1;
            INSERT INTO questions(lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward,status)
            VALUES(v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10,'DRAFT') RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,order_index,difficulty,xp_reward)
            VALUES(v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',v_order,v_question->>'difficulty',10) RETURNING id INTO v_question_revision_id;
            FOR v_option IN SELECT value FROM jsonb_array_elements(v_question->'options') LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_options WHERE question_id=v_question_id),true) RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(question_revision_id,source_option_id,option_text,is_correct,order_index)
                VALUES(v_question_revision_id,v_option_id,v_option->>'text',(v_option->>'isCorrect')::boolean,(SELECT count(*) FROM question_option_revisions WHERE question_revision_id=v_question_revision_id));
            END LOOP;
        END LOOP;
    END LOOP;
END $listening_a2_topic_ten$;
COMMIT;
"""


def audio_output_path(output_dir, file_name):
    if Path(file_name).name != file_name or not file_name.endswith(".mp3"):
        raise ValueError("audio filename must be an MP3 basename")
    output_dir = Path(output_dir).resolve()
    output_dir.mkdir(parents=True, exist_ok=True)
    output_path = output_dir / file_name
    if output_path.exists():
        raise FileExistsError(output_path)
    return output_path


async def synthesize_item(item, output_dir):
    import edge_tts

    output_path = audio_output_path(output_dir, item["fileName"])
    communicate = edge_tts.Communicate(item["script"], item["voice"])
    await communicate.save(str(output_path))
    return output_path


def parse_args():
    parser = argparse.ArgumentParser(description="Build the review-only A2 Listening pilot SQL batch")
    parser.add_argument("--input", type=Path, default=DEFAULT_BATCH)
    parser.add_argument("--output", type=Path, default=DEFAULT_SQL)
    parser.add_argument("--audio-output-dir", type=Path)
    parser.add_argument("--audio-v2-manifest", type=Path, default=DEFAULT_AUDIO_V2)
    parser.add_argument("--validate-only", action="store_true")
    return parser.parse_args()


def main():
    args = parse_args()
    batch = load_batch(args.input)
    if batch.get("orderIndex") == 10:
        audio_path = (
            DEFAULT_AUDIO_V2_TEN
            if args.audio_v2_manifest == DEFAULT_AUDIO_V2
            else args.audio_v2_manifest
        )
        audio = load_audio_v2(audio_path)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_TEN
        for item in audio["items"]:
            output_path = Path(audio_dir, item["fileName"])
            if output_path.is_file() and output_path.stat().st_size > 0:
                continue
            path = asyncio.run(synthesize_audio_v2_item(item, audio_dir))
            print(f"Wrote local audio {path}")
        uploaded = all(
            urlparse(item.get("audioUrl") or "").scheme == "https"
            and bool(urlparse(item.get("audioUrl") or "").netloc)
            and bool(item.get("audioPublicId"))
            for item in audio["items"]
        )
        if not uploaded:
            review = render_topic_ten_review(batch, audio, audio_dir)
            DEFAULT_REVIEW_TEN.parent.mkdir(parents=True, exist_ok=True)
            DEFAULT_REVIEW_TEN.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print(f"Wrote local review metadata to {DEFAULT_REVIEW_TEN}; upload and SQL rendering require explicit approval.")
            return
        sql = render_batch_sql(batch, audio)
        output_path = DEFAULT_SQL_TEN if args.output == DEFAULT_SQL else args.output
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_bytes(sql.encode("utf-8"))
        print(f"Wrote review-only SQL to {output_path}")
        review = render_topic_ten_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_TEN.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_TEN.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_TEN}")
        return
    if batch.get("orderIndex") == 9:
        audio_path = (
            DEFAULT_AUDIO_V2_NINE
            if args.audio_v2_manifest == DEFAULT_AUDIO_V2
            else args.audio_v2_manifest
        )
        audio = load_audio_v2(audio_path)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_NINE
        for item in audio["items"]:
            output_path = Path(audio_dir, item["fileName"])
            if output_path.is_file() and output_path.stat().st_size > 0:
                continue
            path = asyncio.run(synthesize_audio_v2_item(item, audio_dir))
            print(f"Wrote local audio {path}")
        uploaded = all(
            urlparse(item.get("audioUrl") or "").scheme == "https"
            and bool(urlparse(item.get("audioUrl") or "").netloc)
            and bool(item.get("audioPublicId"))
            for item in audio["items"]
        )
        if not uploaded:
            review = render_topic_nine_review(batch, audio, audio_dir)
            DEFAULT_REVIEW_NINE.parent.mkdir(parents=True, exist_ok=True)
            DEFAULT_REVIEW_NINE.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print(f"Wrote local review metadata to {DEFAULT_REVIEW_NINE}; upload and SQL rendering require explicit approval.")
            return
        sql = render_batch_sql(batch, audio)
        output_path = DEFAULT_SQL_NINE if args.output == DEFAULT_SQL else args.output
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_bytes(sql.encode("utf-8"))
        print(f"Wrote review-only SQL to {output_path}")
        review = render_topic_nine_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_NINE.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_NINE.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_NINE}")
        return
    if batch.get("orderIndex") == 8:
        audio_path = (
            DEFAULT_AUDIO_V2_EIGHT
            if args.audio_v2_manifest == DEFAULT_AUDIO_V2
            else args.audio_v2_manifest
        )
        audio = load_audio_v2(audio_path)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_EIGHT
        for item in audio["items"]:
            output_path = Path(audio_dir, item["fileName"])
            if output_path.is_file() and output_path.stat().st_size > 0:
                continue
            path = asyncio.run(synthesize_audio_v2_item(item, audio_dir))
            print(f"Wrote local audio {path}")
        uploaded = all(
            urlparse(item.get("audioUrl") or "").scheme == "https"
            and bool(urlparse(item.get("audioUrl") or "").netloc)
            and bool(item.get("audioPublicId"))
            for item in audio["items"]
        )
        if not uploaded:
            review = render_topic_eight_review(batch, audio, audio_dir)
            DEFAULT_REVIEW_EIGHT.parent.mkdir(parents=True, exist_ok=True)
            DEFAULT_REVIEW_EIGHT.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print(f"Wrote local review metadata to {DEFAULT_REVIEW_EIGHT}; upload and SQL rendering require explicit approval.")
            return
        sql = render_batch_sql(batch, audio)
        output_path = DEFAULT_SQL_EIGHT if args.output == DEFAULT_SQL else args.output
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_bytes(sql.encode("utf-8"))
        print(f"Wrote review-only SQL to {output_path}")
        review = render_topic_eight_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_EIGHT.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_EIGHT.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_EIGHT}")
        return
    if batch.get("orderIndex") == 7:
        audio_path = (
            DEFAULT_AUDIO_V2_SEVEN
            if args.audio_v2_manifest == DEFAULT_AUDIO_V2
            else args.audio_v2_manifest
        )
        audio = load_audio_v2(audio_path)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_SEVEN
        for item in audio["items"]:
            output_path = Path(audio_dir, item["fileName"])
            if output_path.is_file() and output_path.stat().st_size > 0:
                continue
            path = asyncio.run(synthesize_audio_v2_item(item, audio_dir))
            print(f"Wrote local audio {path}")
        uploaded = all(
            urlparse(item.get("audioUrl") or "").scheme == "https"
            and bool(urlparse(item.get("audioUrl") or "").netloc)
            and bool(item.get("audioPublicId"))
            for item in audio["items"]
        )
        if not uploaded:
            review = render_topic_seven_review(batch, audio, audio_dir)
            DEFAULT_REVIEW_SEVEN.parent.mkdir(parents=True, exist_ok=True)
            DEFAULT_REVIEW_SEVEN.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print(f"Wrote local review metadata to {DEFAULT_REVIEW_SEVEN}; upload and SQL rendering require explicit approval.")
            return
        sql = render_batch_sql(batch, audio)
        output_path = DEFAULT_SQL_SEVEN if args.output == DEFAULT_SQL else args.output
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {output_path}")
        review = render_topic_seven_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_SEVEN.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_SEVEN.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_SEVEN}")
        return
    if batch.get("orderIndex") == 3:
        audio = load_audio_v2(DEFAULT_AUDIO_V2_THREE)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        sql = render_batch_sql(batch, audio)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {args.output}")
        if args.audio_output_dir:
            for item in audio["items"]:
                if Path(args.audio_output_dir, item["fileName"]).is_file():
                    continue
                path = asyncio.run(synthesize_audio_v2_item(item, args.audio_output_dir))
                print(f"Wrote local audio {path}")
        review = render_topic_two_review(batch, audio, args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_THREE, sql)
        review["topicOrder"] = 3
        review["audioUploaded"] = False
        review["sqlApplied"] = False
        review_path = DEFAULT_REVIEW_THREE
        review_path.parent.mkdir(parents=True, exist_ok=True)
        review_path.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {review_path}")
        return
    if batch.get("orderIndex") == 5:
        audio = load_audio_v2(DEFAULT_AUDIO_V2_FIVE)
        try:
            validate_audio_v2(audio, batch["lessons"])
        except ValueError as error:
            if str(error) != "uploaded A2 topic audio requires HTTPS URL and public ID":
                raise
            # Uploaded metadata is required for SQL rendering, but not for pre-upload validation or synthesis.
            for item in audio["items"]:
                item.pop("audioUrl", None)
                item.pop("audioPublicId", None)
            validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_FIVE
        if args.audio_output_dir:
            for item in audio["items"]:
                output_path = Path(args.audio_output_dir, item["fileName"])
                if output_path.is_file() and output_path.stat().st_size > 0:
                    continue
                path = asyncio.run(synthesize_audio_v2_item(item, args.audio_output_dir))
                print(f"Wrote local audio {path}")
        if any(not Path(audio_dir, item["fileName"]).is_file() or Path(audio_dir, item["fileName"]).stat().st_size == 0 for item in audio["items"]):
            raise ValueError("topic five local audio must be generated before rendering SQL")
        if any(not (item.get("audioUrl") or "").startswith("https://") or not item.get("audioPublicId") for item in audio["items"]):
            raise ValueError("topic five requires uploaded HTTPS audio metadata before SQL rendering")
        sql = render_batch_sql(batch, audio)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {args.output}")
        review = render_topic_five_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_FIVE.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_FIVE.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_FIVE}")
        return
    if batch.get("orderIndex") == 6:
        audio = load_audio_v2(DEFAULT_AUDIO_V2_SIX)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        audio_dir = args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_SIX
        for item in audio["items"]:
            output_path = Path(audio_dir, item["fileName"])
            if output_path.is_file() and output_path.stat().st_size > 0:
                continue
            path = asyncio.run(synthesize_audio_v2_item(item, audio_dir))
            print(f"Wrote local audio {path}")
        uploaded = all(
            urlparse(item.get("audioUrl") or "").scheme == "https"
            and bool(urlparse(item.get("audioUrl") or "").netloc)
            and bool(item.get("audioPublicId"))
            for item in audio["items"]
        )
        if not uploaded:
            review = render_topic_six_review(batch, audio, audio_dir)
            DEFAULT_REVIEW_SIX.parent.mkdir(parents=True, exist_ok=True)
            DEFAULT_REVIEW_SIX.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
            print(f"Wrote local review metadata to {DEFAULT_REVIEW_SIX}; upload and SQL rendering require explicit approval.")
            return
        sql = render_batch_sql(batch, audio)
        output_path = DEFAULT_SQL_SIX if args.output == DEFAULT_SQL else args.output
        output_path.parent.mkdir(parents=True, exist_ok=True)
        output_path.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {output_path}")
        review = render_topic_six_review(batch, audio, audio_dir, sql)
        DEFAULT_REVIEW_SIX.parent.mkdir(parents=True, exist_ok=True)
        DEFAULT_REVIEW_SIX.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {DEFAULT_REVIEW_SIX}")
        return
    if batch.get("orderIndex") == 4:
        audio = load_audio_v2(DEFAULT_AUDIO_V2_FOUR)
        validate_audio_v2(audio, batch["lessons"])
        if any(not (item.get("audioUrl") or "").startswith("https://") or not item.get("audioPublicId") for item in audio["items"]):
            raise ValueError("topic four requires uploaded HTTPS audio metadata before SQL rendering")
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        sql = render_batch_sql(batch, audio)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {args.output}")
        if args.audio_output_dir:
            for item in audio["items"]:
                if Path(args.audio_output_dir, item["fileName"]).is_file():
                    continue
                path = asyncio.run(synthesize_audio_v2_item(item, args.audio_output_dir))
                print(f"Wrote local audio {path}")
        review = render_topic_four_review(batch, audio, args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_FOUR, sql)
        review_path = DEFAULT_REVIEW_FOUR
        review_path.parent.mkdir(parents=True, exist_ok=True)
        review_path.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {review_path}")
        return
    if batch.get("orderIndex") == 2:
        audio = load_audio_v2(DEFAULT_AUDIO_V2_TWO)
        validate_audio_v2(audio, batch["lessons"])
        if args.validate_only:
            print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
            return
        sql = render_batch_sql(batch)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(sql, encoding="utf-8")
        print(f"Wrote review-only SQL to {args.output}")
        if args.audio_output_dir:
            for item in audio["items"]:
                path = asyncio.run(synthesize_audio_v2_item(item, args.audio_output_dir))
                print(f"Wrote local audio {path}")
        review = render_topic_two_review(batch, audio, args.audio_output_dir or DEFAULT_AUDIO_OUTPUT_TWO, sql)
        review_path = DEFAULT_REVIEW_TWO
        review_path.parent.mkdir(parents=True, exist_ok=True)
        review_path.write_text(json.dumps(review, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print(f"Wrote review-only metadata to {review_path}")
        return
    audio_v2 = load_audio_v2(args.audio_v2_manifest)
    validate_audio_v2(audio_v2, batch["lessons"])
    if args.validate_only:
        print(f"Validated {len(batch['lessons'])} lessons and {sum(len(x['questions']) for x in batch['lessons'])} questions")
        return
    sql = render_batch_sql(batch)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(sql, encoding="utf-8")
    print(f"Wrote review-only SQL to {args.output}")
    if args.audio_output_dir:
        for item in audio_v2["items"]:
            path = asyncio.run(synthesize_audio_v2_item(item, args.audio_output_dir))
            print(f"Wrote local audio {path}")


if __name__ == "__main__":
    main()
