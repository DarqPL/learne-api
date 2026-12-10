-- Review-only append for Timetables and Schedules topic 3; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_three$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_topic_one_id BIGINT;
    v_topic_two_id BIGINT;
    v_topic_one_revision_id BIGINT;
    v_topic_two_revision_id BIGINT;
    v_source_topic_count INTEGER;
    v_topic_one_count INTEGER;
    v_topic_two_count INTEGER;
    v_topic_three_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_id BIGINT;
    v_topic_revision_id BIGINT;
    v_lesson_id BIGINT;
    v_lesson_revision_id BIGINT;
    v_question_id BIGINT;
    v_question_revision_id BIGINT;
    v_option_id BIGINT;
    v_lesson JSONB;
    v_question JSONB;
    v_option JSONB;
    v_payload JSONB := $learne_a2_reading_topic_three_payload_f7a3c7de9c13${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"timetables-and-schedules","topicName":"Timetables and Schedules","topicOrder":3,"lessons":[{"lessonId":"weekly-class-timetable","title":"A Weekly Class Timetable","situation":"weekly-class-timetable","readingText":"Fictional practice schedule: Cedar School weekly classes.\nThe table shows the usual times. This week only, the Wednesday Science class starts at 10:15 in Room 6.\nDay | Class | Start time | Room\nMonday | Reading | 09:00 | Room 1\nTuesday | Art | 09:30 | Room 2\nWednesday | Science | 10:00 | Room 3\nThursday | Music | 10:30 | Room 4\nFriday | Garden Club | 11:00 | Room 5\nNotice: Use the changed Wednesday time and room for this week.","questions":[{"questionText":"What time does Reading start on Monday?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"09:00","isCorrect":true},{"text":"09:30","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"10:30","isCorrect":false}],"correctAnswer":"09:00","evidenceExcerpt":"Monday | Reading | 09:00 | Room 1","explanation":"The timetable row says Monday | Reading | 09:00 | Room 1. Reading starts at 09:00."},{"questionText":"Which room is used for Music on Thursday?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Room 2","isCorrect":false},{"text":"Room 3","isCorrect":false},{"text":"Room 4","isCorrect":true},{"text":"Room 5","isCorrect":false}],"correctAnswer":"Room 4","evidenceExcerpt":"Thursday | Music | 10:30 | Room 4","explanation":"The timetable row says Thursday | Music | 10:30 | Room 4. Music is in Room 4."},{"questionText":"What class is on Tuesday?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Reading","isCorrect":false},{"text":"Art","isCorrect":true},{"text":"Music","isCorrect":false},{"text":"Garden Club","isCorrect":false}],"correctAnswer":"Art","evidenceExcerpt":"Tuesday | Art | 09:30 | Room 2","explanation":"The timetable row says Tuesday | Art | 09:30 | Room 2. The Tuesday class is Art."},{"questionText":"On which day is Garden Club?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Monday","isCorrect":false},{"text":"Tuesday","isCorrect":false},{"text":"Thursday","isCorrect":false},{"text":"Friday","isCorrect":true}],"correctAnswer":"Friday","evidenceExcerpt":"Friday | Garden Club | 11:00 | Room 5","explanation":"The timetable row says Friday | Garden Club | 11:00 | Room 5. Garden Club is on Friday."},{"questionText":"Which time is earlier: the Wednesday Science start or the Thursday Music start?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"10:00","isCorrect":true},{"text":"10:30","isCorrect":false},{"text":"10:45","isCorrect":false},{"text":"11:00","isCorrect":false}],"correctAnswer":"10:00","evidenceExcerpt":"Wednesday | Science | 10:00 | Room 3\nThursday | Music | 10:30 | Room 4","explanation":"The rows show Wednesday Science at 10:00 and Thursday Music at 10:30. Wednesday Science starts earlier."},{"questionText":"Which class starts at 11:00?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Reading","isCorrect":false},{"text":"Art","isCorrect":false},{"text":"Science","isCorrect":false},{"text":"Garden Club","isCorrect":true}],"correctAnswer":"Garden Club","evidenceExcerpt":"Friday | Garden Club | 11:00 | Room 5","explanation":"The timetable row says Friday | Garden Club | 11:00 | Room 5. Garden Club starts at 11:00."},{"questionText":"Which room is used for Tuesday Art?","knowledgePoint":"labels-and-times","difficulty":"A2","options":[{"text":"Room 1","isCorrect":false},{"text":"Room 2","isCorrect":true},{"text":"Room 4","isCorrect":false},{"text":"Room 6","isCorrect":false}],"correctAnswer":"Room 2","evidenceExcerpt":"Tuesday | Art | 09:30 | Room 2","explanation":"The Tuesday row lists Art in Room 2."},{"questionText":"What time does Wednesday Science start this week?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"10:00","isCorrect":false},{"text":"10:15","isCorrect":true},{"text":"10:30","isCorrect":false},{"text":"11:00","isCorrect":false}],"correctAnswer":"10:15","evidenceExcerpt":"This week only, the Wednesday Science class starts at 10:15 in Room 6.","explanation":"The notice says, \"This week only, the Wednesday Science class starts at 10:15 in Room 6.\" The changed time is 10:15."},{"questionText":"Which room is Wednesday Science in this week?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"Room 3","isCorrect":false},{"text":"Room 4","isCorrect":false},{"text":"Room 5","isCorrect":false},{"text":"Room 6","isCorrect":true}],"correctAnswer":"Room 6","evidenceExcerpt":"This week only, the Wednesday Science class starts at 10:15 in Room 6.","explanation":"The notice gives Room 6 for Wednesday Science this week."},{"questionText":"What is the usual start time for Thursday Music?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"09:30","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"10:30","isCorrect":true},{"text":"11:00","isCorrect":false}],"correctAnswer":"10:30","evidenceExcerpt":"Thursday | Music | 10:30 | Room 4","explanation":"The usual timetable lists Thursday Music at 10:30."}]},{"lessonId":"museum-visit-schedule","title":"Museum Visit Schedule","situation":"museum-visit-schedule","readingText":"Fictional practice schedule: Riverglass Museum visits.\nOpening time and tour time are different. Meet at the place named in the last column.\nPeriod | Opening time | Tour time | Meeting point\nEarly visit | 09:00 | 09:30 | Main desk\nMidday visit | 11:00 | 11:30 | Blue Hall\nAfternoon visit | 13:00 | 13:30 | Garden door\nLate visit | 15:00 | 15:30 | West desk\nThe schedule is only for this reading activity.","questions":[{"questionText":"What time does the Early visit open?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"09:00","isCorrect":true},{"text":"09:30","isCorrect":false},{"text":"11:00","isCorrect":false},{"text":"13:00","isCorrect":false}],"correctAnswer":"09:00","evidenceExcerpt":"Early visit | 09:00 | 09:30 | Main desk","explanation":"The Early visit row lists an opening time of 09:00."},{"questionText":"What time does the Midday visit tour start?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"11:00","isCorrect":false},{"text":"11:30","isCorrect":true},{"text":"13:00","isCorrect":false},{"text":"13:30","isCorrect":false}],"correctAnswer":"11:30","evidenceExcerpt":"Midday visit | 11:00 | 11:30 | Blue Hall","explanation":"The Midday visit row lists the tour time as 11:30."},{"questionText":"Where do visitors meet for the Afternoon visit?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Main desk","isCorrect":false},{"text":"Blue Hall","isCorrect":false},{"text":"Garden door","isCorrect":true},{"text":"West desk","isCorrect":false}],"correctAnswer":"Garden door","evidenceExcerpt":"Afternoon visit | 13:00 | 13:30 | Garden door","explanation":"The Afternoon visit row names Garden door as the meeting point."},{"questionText":"Which visit opens at 15:00?","knowledgePoint":"labels-and-times","difficulty":"A2","options":[{"text":"Early visit","isCorrect":false},{"text":"Midday visit","isCorrect":false},{"text":"Afternoon visit","isCorrect":false},{"text":"Late visit","isCorrect":true}],"correctAnswer":"Late visit","evidenceExcerpt":"Late visit | 15:00 | 15:30 | West desk","explanation":"The Late visit row shows its opening time is 15:00."},{"questionText":"What is the latest tour start time?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"09:30","isCorrect":false},{"text":"11:30","isCorrect":false},{"text":"13:30","isCorrect":false},{"text":"15:30","isCorrect":true}],"correctAnswer":"15:30","evidenceExcerpt":"Early visit | 09:00 | 09:30 | Main desk\nMidday visit | 11:00 | 11:30 | Blue Hall\nAfternoon visit | 13:00 | 13:30 | Garden door\nLate visit | 15:00 | 15:30 | West desk","explanation":"The schedule lists tour times of 09:30, 11:30, 13:30, and 15:30. The latest is 15:30."},{"questionText":"Which visit comes after the Midday visit in the schedule?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"Early visit","isCorrect":false},{"text":"Afternoon visit","isCorrect":true},{"text":"Late visit","isCorrect":false},{"text":"No visit follows it","isCorrect":false}],"correctAnswer":"Afternoon visit","evidenceExcerpt":"Midday visit | 11:00 | 11:30 | Blue Hall\nAfternoon visit | 13:00 | 13:30 | Garden door","explanation":"The schedule lists Afternoon visit after Midday visit."},{"questionText":"Where do visitors meet for the Early visit?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Main desk","isCorrect":true},{"text":"Blue Hall","isCorrect":false},{"text":"Garden door","isCorrect":false},{"text":"West desk","isCorrect":false}],"correctAnswer":"Main desk","evidenceExcerpt":"Early visit | 09:00 | 09:30 | Main desk","explanation":"The Early visit row gives Main desk as the meeting point."},{"questionText":"Which tour starts first, Early visit or Midday visit?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"09:30","isCorrect":true},{"text":"11:30","isCorrect":false},{"text":"13:30","isCorrect":false},{"text":"15:30","isCorrect":false}],"correctAnswer":"09:30","evidenceExcerpt":"Early visit | 09:00 | 09:30 | Main desk\nMidday visit | 11:00 | 11:30 | Blue Hall","explanation":"The first two tour times are 09:30 and 11:30. The 09:30 tour starts first."},{"questionText":"What time does the Midday visit open?","knowledgePoint":"labels-and-times","difficulty":"A2","options":[{"text":"09:00","isCorrect":false},{"text":"09:30","isCorrect":false},{"text":"11:00","isCorrect":true},{"text":"11:30","isCorrect":false}],"correctAnswer":"11:00","evidenceExcerpt":"Midday visit | 11:00 | 11:30 | Blue Hall","explanation":"The row separates opening time from tour time. The opening time is 11:00."},{"questionText":"What time does the Late visit tour start?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"13:00","isCorrect":false},{"text":"13:30","isCorrect":false},{"text":"15:00","isCorrect":false},{"text":"15:30","isCorrect":true}],"correctAnswer":"15:30","evidenceExcerpt":"Late visit | 15:00 | 15:30 | West desk","explanation":"The Late visit row lists its tour time as 15:30."}]},{"lessonId":"local-bus-day-schedule","title":"A Local Bus Day Schedule","situation":"local-bus-day-schedule","readingText":"Fictional practice schedule: Mapleford town bus.\nAll times are shown as printed. Each row is one departure for the named direction.\nStop | Direction | Departure time\nOak Square | North to Library | 08:10\nOak Square | North to Museum | 08:40\nMarket Lane | South to Station | 08:25\nMarket Lane | South to Park | 08:55\nHill Park | East to Station | 08:35\nHill Park | East to Library | 09:05\nThis made-up schedule is not a real bus service.","questions":[{"questionText":"What time does the bus leave Oak Square for the Library?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"08:10","isCorrect":true},{"text":"08:25","isCorrect":false},{"text":"08:40","isCorrect":false},{"text":"09:05","isCorrect":false}],"correctAnswer":"08:10","evidenceExcerpt":"Oak Square | North to Library | 08:10","explanation":"The Oak Square row for the Library gives a departure time of 08:10."},{"questionText":"Which direction goes from Market Lane to the Park?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"North to Library","isCorrect":false},{"text":"North to Museum","isCorrect":false},{"text":"South to Park","isCorrect":true},{"text":"East to Library","isCorrect":false}],"correctAnswer":"South to Park","evidenceExcerpt":"Market Lane | South to Park | 08:55","explanation":"The Market Lane row for the Park says South to Park."},{"questionText":"Which stop has a departure at 08:35?","knowledgePoint":"labels-and-times","difficulty":"A2","options":[{"text":"Oak Square","isCorrect":false},{"text":"Market Lane","isCorrect":false},{"text":"Hill Park","isCorrect":true},{"text":"Mapleford Hall","isCorrect":false}],"correctAnswer":"Hill Park","evidenceExcerpt":"Hill Park | East to Station | 08:35","explanation":"The row with 08:35 starts at Hill Park."},{"questionText":"What time does the Oak Square bus to the Museum leave?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"08:10","isCorrect":false},{"text":"08:25","isCorrect":false},{"text":"08:40","isCorrect":true},{"text":"08:55","isCorrect":false}],"correctAnswer":"08:40","evidenceExcerpt":"Oak Square | North to Museum | 08:40","explanation":"The Oak Square row for the Museum lists 08:40."},{"questionText":"Which stop serves the South to Park trip at 08:55?","knowledgePoint":"labels-and-times","difficulty":"A2","options":[{"text":"Oak Square","isCorrect":false},{"text":"Market Lane","isCorrect":true},{"text":"Hill Park","isCorrect":false},{"text":"River Road","isCorrect":false}],"correctAnswer":"Market Lane","evidenceExcerpt":"Market Lane | South to Park | 08:55","explanation":"The row for South to Park at 08:55 starts at Market Lane."},{"questionText":"Which departure is earlier at Oak Square?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"08:10","isCorrect":true},{"text":"08:40","isCorrect":false},{"text":"08:25","isCorrect":false},{"text":"09:05","isCorrect":false}],"correctAnswer":"08:10","evidenceExcerpt":"Oak Square | North to Library | 08:10\nOak Square | North to Museum | 08:40","explanation":"The Library bus leaves at 08:10 and the Museum bus at 08:40. The Library bus is earlier."},{"questionText":"What is the latest departure time in the table?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"08:35","isCorrect":false},{"text":"08:40","isCorrect":false},{"text":"08:55","isCorrect":false},{"text":"09:05","isCorrect":true}],"correctAnswer":"09:05","evidenceExcerpt":"Oak Square | North to Library | 08:10\nOak Square | North to Museum | 08:40\nMarket Lane | South to Station | 08:25\nMarket Lane | South to Park | 08:55\nHill Park | East to Station | 08:35\nHill Park | East to Library | 09:05","explanation":"The departure times are 08:10, 08:40, 08:25, 08:55, 08:35, and 09:05. The latest is 09:05."},{"questionText":"Which direction is shown for the Hill Park trip to the Library?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"North to Library","isCorrect":false},{"text":"South to Station","isCorrect":false},{"text":"East to Station","isCorrect":false},{"text":"East to Library","isCorrect":true}],"correctAnswer":"East to Library","evidenceExcerpt":"Hill Park | East to Library | 09:05","explanation":"The Hill Park to Library row says East to Library."},{"questionText":"What time does the Market Lane bus to the Station leave?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"08:10","isCorrect":false},{"text":"08:25","isCorrect":true},{"text":"08:35","isCorrect":false},{"text":"08:55","isCorrect":false}],"correctAnswer":"08:25","evidenceExcerpt":"Market Lane | South to Station | 08:25","explanation":"The Market Lane row for the Station gives 08:25."},{"questionText":"Which Oak Square departure is later?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"08:10","isCorrect":false},{"text":"08:25","isCorrect":false},{"text":"08:40","isCorrect":true},{"text":"08:35","isCorrect":false}],"correctAnswer":"08:40","evidenceExcerpt":"Oak Square | North to Library | 08:10\nOak Square | North to Museum | 08:40","explanation":"The two Oak Square departures are 08:10 and 08:40. The 08:40 departure is later."}]},{"lessonId":"club-activities-calendar","title":"Club Activities Calendar","situation":"club-activities-calendar","readingText":"Fictional practice calendar: Green Door Club.\nThe dates are listed in the order shown. An earlier draft listed Quiz night on 12 June. It is now on 19 June at 18:00; the table shows the new plan.\nDate | Time | Activity | Place\n5 June | 17:00 | Board games | Room 1\n12 June | 17:15 | Open studio | Room 2\n19 June | 18:00 | Quiz night | Room 3\n26 June | 17:30 | Garden planning | Courtyard\nThese dates are only for this reading activity.","questions":[{"questionText":"What date is Board games on?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"5 June","isCorrect":true},{"text":"12 June","isCorrect":false},{"text":"19 June","isCorrect":false},{"text":"26 June","isCorrect":false}],"correctAnswer":"5 June","evidenceExcerpt":"5 June | 17:00 | Board games | Room 1","explanation":"The Board games row is dated 5 June."},{"questionText":"What time does Open studio begin?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"17:00","isCorrect":false},{"text":"17:15","isCorrect":true},{"text":"17:30","isCorrect":false},{"text":"18:00","isCorrect":false}],"correctAnswer":"17:15","evidenceExcerpt":"12 June | 17:15 | Open studio | Room 2","explanation":"The Open studio row lists the time as 17:15."},{"questionText":"Where is Garden planning?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Room 1","isCorrect":false},{"text":"Room 2","isCorrect":false},{"text":"Room 3","isCorrect":false},{"text":"Courtyard","isCorrect":true}],"correctAnswer":"Courtyard","evidenceExcerpt":"26 June | 17:30 | Garden planning | Courtyard","explanation":"The Garden planning row gives Courtyard as the place."},{"questionText":"Which activity is listed for 19 June?","knowledgePoint":"finding-information","difficulty":"A2","options":[{"text":"Board games","isCorrect":false},{"text":"Open studio","isCorrect":false},{"text":"Quiz night","isCorrect":true},{"text":"Garden planning","isCorrect":false}],"correctAnswer":"Quiz night","evidenceExcerpt":"19 June | 18:00 | Quiz night | Room 3","explanation":"The 19 June row lists Quiz night."},{"questionText":"Which activity comes first, Board games or Open studio?","knowledgePoint":"comparing-entries","difficulty":"A2","options":[{"text":"Board games","isCorrect":true},{"text":"Open studio","isCorrect":false},{"text":"They are on the same date","isCorrect":false},{"text":"The calendar does not say","isCorrect":false}],"correctAnswer":"Board games","evidenceExcerpt":"5 June | 17:00 | Board games | Room 1\n12 June | 17:15 | Open studio | Room 2","explanation":"The dates show Board games on 5 June and Open studio on 12 June. Board games comes first."},{"questionText":"Which activity follows Open studio in the calendar?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"Board games","isCorrect":false},{"text":"Quiz night","isCorrect":true},{"text":"Garden planning","isCorrect":false},{"text":"No activity follows it","isCorrect":false}],"correctAnswer":"Quiz night","evidenceExcerpt":"12 June | 17:15 | Open studio | Room 2\n19 June | 18:00 | Quiz night | Room 3","explanation":"The next listed row after Open studio is Quiz night."},{"questionText":"What time is Quiz night on the new plan?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"17:00","isCorrect":false},{"text":"17:15","isCorrect":false},{"text":"17:30","isCorrect":false},{"text":"18:00","isCorrect":true}],"correctAnswer":"18:00","evidenceExcerpt":"An earlier draft listed Quiz night on 12 June. It is now on 19 June at 18:00; the table shows the new plan.","explanation":"The notice says Quiz night is now on 19 June at 18:00."},{"questionText":"What is the last date in the calendar?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"5 June","isCorrect":false},{"text":"12 June","isCorrect":false},{"text":"19 June","isCorrect":false},{"text":"26 June","isCorrect":true}],"correctAnswer":"26 June","evidenceExcerpt":"5 June | 17:00 | Board games | Room 1\n12 June | 17:15 | Open studio | Room 2\n19 June | 18:00 | Quiz night | Room 3\n26 June | 17:30 | Garden planning | Courtyard","explanation":"The calendar dates are 5, 12, 19, and 26 June in order. The last date is 26 June."},{"questionText":"On which new date is Quiz night?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"5 June","isCorrect":false},{"text":"12 June","isCorrect":false},{"text":"19 June","isCorrect":true},{"text":"26 June","isCorrect":false}],"correctAnswer":"19 June","evidenceExcerpt":"An earlier draft listed Quiz night on 12 June. It is now on 19 June at 18:00; the table shows the new plan.","explanation":"The notice states that Quiz night is now on 19 June."},{"questionText":"Which activity is last in the listed order?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"Board games","isCorrect":false},{"text":"Open studio","isCorrect":false},{"text":"Quiz night","isCorrect":false},{"text":"Garden planning","isCorrect":true}],"correctAnswer":"Garden planning","evidenceExcerpt":"5 June | 17:00 | Board games | Room 1\n12 June | 17:15 | Open studio | Room 2\n19 June | 18:00 | Quiz night | Room 3\n26 June | 17:30 | Garden planning | Courtyard","explanation":"The final table row lists Garden planning."}]}]}$learne_a2_reading_topic_three_payload_f7a3c7de9c13$::jsonb;
    v_lesson_order INTEGER := 0;
    v_question_order INTEGER;
    v_option_order INTEGER;
BEGIN
    SELECT count(*) INTO v_teacher_count
    FROM users
    WHERE email = v_payload #>> '{course,teacherEmail}'
      AND role = 'TEACHER' AND is_active AND NOT is_locked;
    IF v_teacher_count <> 1 THEN
        RAISE EXCEPTION 'Target active unlocked teacher is missing or ambiguous';
    END IF;

    SELECT id INTO v_teacher_id
    FROM users
    WHERE email = v_payload #>> '{course,teacherEmail}'
      AND role = 'TEACHER' AND is_active AND NOT is_locked
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target teacher changed during preflight';
    END IF;

    PERFORM 1 FROM courses c WHERE c.id=v_course_id FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target course ID does not exist';
    END IF;
    PERFORM 1 FROM course_revisions cr
    WHERE cr.id=v_revision_id AND cr.course_id=v_course_id
    FOR UPDATE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Target revision ID does not belong to the target course';
    END IF;

    IF EXISTS (
        SELECT 1 FROM courses c
        WHERE c.name = v_payload #>> '{course,name}' AND c.id <> v_course_id
    ) THEN
        RAISE EXCEPTION 'A course with the target name already exists';
    END IF;
    IF EXISTS (
        SELECT 1 FROM courses c
        WHERE c.teacher_id=v_teacher_id AND c.type='READING' AND c.level='A2'
          AND c.id <> v_course_id
    ) THEN
        RAISE EXCEPTION 'Another A2 Reading course exists for the target teacher';
    END IF;

    IF NOT EXISTS (
        SELECT 1
        FROM courses c
        JOIN course_revisions cr ON cr.course_id=c.id
        WHERE c.id=v_course_id AND c.teacher_id=v_teacher_id
          AND c.name = v_payload #>> '{course,name}'
          AND c.type='READING' AND c.level='A2' AND c.status='DRAFT'
          AND c.published_at IS NULL
          AND cr.id=v_revision_id AND cr.teacher_id=v_teacher_id
          AND cr.name=c.name AND cr.type='READING' AND cr.level='A2' AND cr.status='DRAFT'
          AND cr.published_at IS NULL
          AND cr.revision_number = (
              SELECT max(latest.revision_number)
              FROM course_revisions latest
              WHERE latest.course_id=c.id
          )
    ) THEN
        RAISE EXCEPTION 'Target draft course or latest draft revision identity mismatch';
    END IF;
    IF (
        SELECT count(*) FROM course_revisions cr
        WHERE cr.course_id=v_course_id AND cr.status='DRAFT'
    ) <> 1 THEN
        RAISE EXCEPTION 'Target course must have exactly one draft revision';
    END IF;

    SELECT count(*) INTO v_source_topic_count
    FROM topics t WHERE t.course_id=v_course_id;
    IF v_source_topic_count <> 2 THEN
        RAISE EXCEPTION 'Topics 1 and 2 must be the only existing source topics';
    END IF;
    SELECT count(*) INTO v_topic_one_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Everyday Messages and Emails'
      AND t.order_index=1;
    IF v_topic_one_count <> 1 THEN
        RAISE EXCEPTION 'Topic 1 source identity mismatch';
    END IF;
    SELECT t.id INTO v_topic_one_id
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Everyday Messages and Emails'
      AND t.order_index=1
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 1 source changed during preflight';
    END IF;

    SELECT count(*) INTO v_topic_two_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Signs and Public Notices'
      AND t.order_index=2;
    IF v_topic_two_count <> 1 THEN
        RAISE EXCEPTION 'Topic 2 source identity mismatch';
    END IF;
    SELECT t.id INTO v_topic_two_id
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Signs and Public Notices'
      AND t.order_index=2
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 2 source changed during preflight';
    END IF;

    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 2 THEN
        RAISE EXCEPTION 'The target revision must contain only Topic 1 and Topic 2 snapshots before append';
    END IF;
    SELECT tr.id INTO v_topic_one_revision_id
    FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id AND tr.source_topic_id=v_topic_one_id
      AND tr.name='Everyday Messages and Emails' AND tr.order_index=1
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 1 revision snapshot does not match its source';
    END IF;
    SELECT tr.id INTO v_topic_two_revision_id
    FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id AND tr.source_topic_id=v_topic_two_id
      AND tr.name='Signs and Public Notices' AND tr.order_index=2
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 2 revision snapshot does not match its source';
    END IF;

    SELECT count(*) INTO v_topic_three_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.order_index=3;
    IF v_topic_three_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=3
    ) THEN
        RAISE EXCEPTION 'Topic three must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 4 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 4 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 3 THEN
        RAISE EXCEPTION 'Only topic order 3 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,3)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,3)
    RETURNING id INTO v_topic_revision_id;

    FOR v_lesson IN
        SELECT lesson.value
        FROM jsonb_array_elements(v_payload->'lessons') WITH ORDINALITY AS lesson(value, ordinality)
        ORDER BY lesson.ordinality
    LOOP
        v_lesson_order := v_lesson_order + 1;
        INSERT INTO lessons(
            topic_id,teacher_id,title,description,content,skill_type,audio_url,audio_public_id,
            order_index,xp_reward,is_placement_test,status
        )
        VALUES(
            v_topic_id,v_teacher_id,v_lesson->>'title',v_lesson->>'title',v_lesson->>'readingText',
            'READING',NULL,NULL,v_lesson_order,0,false,'DRAFT'
        )
        RETURNING id INTO v_lesson_id;
        INSERT INTO lesson_revisions(
            topic_revision_id,source_lesson_id,teacher_id,title,description,content,skill_type,
            audio_url,audio_public_id,order_index,xp_reward,is_placement_test
        )
        VALUES(
            v_topic_revision_id,v_lesson_id,v_teacher_id,v_lesson->>'title',v_lesson->>'title',
            v_lesson->>'readingText','READING',NULL,NULL,v_lesson_order,0,false
        )
        RETURNING id INTO v_lesson_revision_id;

        v_question_order := 0;
        FOR v_question IN
            SELECT question.value
            FROM jsonb_array_elements(v_lesson->'questions') WITH ORDINALITY AS question(value, ordinality)
            ORDER BY question.ordinality
        LOOP
            v_question_order := v_question_order + 1;
            INSERT INTO questions(
                lesson_id,teacher_id,type,question_text,explanation,correct_answer,knowledge_point,
                order_index,difficulty,xp_reward,status
            )
            VALUES(
                v_lesson_id,v_teacher_id,'MULTIPLE_CHOICE',v_question->>'questionText',
                v_question->>'explanation',v_question->>'correctAnswer',v_question->>'knowledgePoint',
                v_question_order,v_question->>'difficulty',10,'DRAFT'
            )
            RETURNING id INTO v_question_id;
            INSERT INTO question_revisions(
                lesson_revision_id,source_question_id,teacher_id,type,question_text,explanation,
                correct_answer,knowledge_point,order_index,difficulty,xp_reward
            )
            VALUES(
                v_lesson_revision_id,v_question_id,v_teacher_id,'MULTIPLE_CHOICE',
                v_question->>'questionText',v_question->>'explanation',v_question->>'correctAnswer',
                v_question->>'knowledgePoint',v_question_order,v_question->>'difficulty',10
            )
            RETURNING id INTO v_question_revision_id;

            v_option_order := 0;
            FOR v_option IN
                SELECT answer_option.value
                FROM jsonb_array_elements(v_question->'options') WITH ORDINALITY AS answer_option(value, ordinality)
                ORDER BY answer_option.ordinality
            LOOP
                INSERT INTO question_options(question_id,option_text,is_correct,order_index,is_active)
                VALUES(
                    v_question_id,v_option->>'text',(v_option->>'isCorrect')::boolean,v_option_order,true
                )
                RETURNING id INTO v_option_id;
                INSERT INTO question_option_revisions(
                    question_revision_id,source_option_id,option_text,is_correct,order_index
                )
                VALUES(
                    v_question_revision_id,v_option_id,v_option->>'text',
                    (v_option->>'isCorrect')::boolean,v_option_order
                );
                v_option_order := v_option_order + 1;
            END LOOP;
        END LOOP;
    END LOOP;
END $a2_reading_topic_three$;
COMMIT;
