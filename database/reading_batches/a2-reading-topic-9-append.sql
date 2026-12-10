-- Review-only append for Appointments and Health Information topic 9; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_nine$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_nine_count INTEGER;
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
    v_payload JSONB := $a2_reading_topic_nine_payload${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"appointments-health-information","topicName":"Appointments and Health Information","topicOrder":9,"lessons":[{"lessonId":"appointment-confirmation","title":"An Appointment Confirmation","situation":"appointment-confirmation-details","readingText":"Fictional practice notice. Maya has an appointment at Cedar Clinic on Monday, 18 May 2026. Her appointment begins at 10:30 in Room 2. The Garden Lane entrance is beside the reception desk. For a different time, Maya can speak to reception. The desk is open from 09:00 until 16:00 on weekdays. She should contact the desk before Friday, 15 May 2026. The confirmation card is blue. The waiting area opens at 10:15. The clinic information board is near Room 2. Visitors can ask reception about the building.","questions":[{"questionText":"Who has the appointment?","knowledgePoint":"visitor_name","difficulty":"A2","options":[{"text":"Maya","isCorrect":true},{"text":"Lina","isCorrect":false},{"text":"Noah","isCorrect":false},{"text":"Sam","isCorrect":false}],"correctAnswer":"Maya","evidenceExcerpt":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026.","explanation":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026."},{"questionText":"Which clinic is named in the notice?","knowledgePoint":"clinic_name","difficulty":"A2","options":[{"text":"Oak Clinic","isCorrect":false},{"text":"Cedar Clinic","isCorrect":true},{"text":"River Clinic","isCorrect":false},{"text":"Garden Clinic","isCorrect":false}],"correctAnswer":"Cedar Clinic","evidenceExcerpt":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026.","explanation":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026."},{"questionText":"On what date is Maya's appointment?","knowledgePoint":"appointment_date","difficulty":"A2","options":[{"text":"Friday, 15 May 2026","isCorrect":false},{"text":"Monday, 25 May 2026","isCorrect":false},{"text":"Monday, 18 May 2026","isCorrect":true},{"text":"Thursday, 28 May 2026","isCorrect":false}],"correctAnswer":"Monday, 18 May 2026","evidenceExcerpt":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026.","explanation":"Maya has an appointment at Cedar Clinic on Monday, 18 May 2026."},{"questionText":"What time does the appointment begin?","knowledgePoint":"appointment_time","difficulty":"A2","options":[{"text":"09:00","isCorrect":false},{"text":"10:15","isCorrect":false},{"text":"16:00","isCorrect":false},{"text":"10:30","isCorrect":true}],"correctAnswer":"10:30","evidenceExcerpt":"Her appointment begins at 10:30 in Room 2.","explanation":"Her appointment begins at 10:30 in Room 2."},{"questionText":"Where does the appointment take place?","knowledgePoint":"appointment_room","difficulty":"A2","options":[{"text":"Room 2","isCorrect":true},{"text":"Room 4","isCorrect":false},{"text":"Oak Hall","isCorrect":false},{"text":"The front desk","isCorrect":false}],"correctAnswer":"Room 2","evidenceExcerpt":"Her appointment begins at 10:30 in Room 2.","explanation":"Her appointment begins at 10:30 in Room 2."},{"questionText":"Where is the Garden Lane entrance?","knowledgePoint":"entrance_location","difficulty":"A2","options":[{"text":"Across from the reception desk","isCorrect":false},{"text":"Near the library door","isCorrect":false},{"text":"Beside the reception desk","isCorrect":true},{"text":"Across from Oak Hall","isCorrect":false}],"correctAnswer":"Beside the reception desk","evidenceExcerpt":"The Garden Lane entrance is beside the reception desk.","explanation":"The Garden Lane entrance is beside the reception desk."},{"questionText":"Who can Maya speak to for a different time?","knowledgePoint":"rescheduling_contact","difficulty":"A2","options":[{"text":"The information board","isCorrect":false},{"text":"Reception","isCorrect":true},{"text":"The library","isCorrect":false},{"text":"The waiting area","isCorrect":false}],"correctAnswer":"Reception","evidenceExcerpt":"For a different time, Maya can speak to reception.","explanation":"For a different time, Maya can speak to reception."},{"questionText":"When is the desk open on weekdays?","knowledgePoint":"desk_opening_hours","difficulty":"A2","options":[{"text":"08:30 until 17:00","isCorrect":false},{"text":"10:15 until 16:00","isCorrect":false},{"text":"09:00 until 16:00","isCorrect":true},{"text":"09:00 until 18:00","isCorrect":false}],"correctAnswer":"09:00 until 16:00","evidenceExcerpt":"The desk is open from 09:00 until 16:00 on weekdays.","explanation":"The desk is open from 09:00 until 16:00 on weekdays."},{"questionText":"By when should Maya contact the desk?","knowledgePoint":"rescheduling_deadline","difficulty":"A2","options":[{"text":"Before Friday, 15 May 2026","isCorrect":true},{"text":"After Monday, 18 May","isCorrect":false},{"text":"Before Thursday, 28 May","isCorrect":false},{"text":"On Tuesday, 26 May","isCorrect":false}],"correctAnswer":"Before Friday, 15 May 2026","evidenceExcerpt":"She should contact the desk before Friday, 15 May 2026.","explanation":"She should contact the desk before Friday, 15 May 2026."},{"questionText":"What colour is the confirmation card?","knowledgePoint":"card_colour","difficulty":"A2","options":[{"text":"Green","isCorrect":false},{"text":"Blue","isCorrect":true},{"text":"White","isCorrect":false},{"text":"Red","isCorrect":false}],"correctAnswer":"Blue","evidenceExcerpt":"The confirmation card is blue.","explanation":"The confirmation card is blue."}]},{"lessonId":"clinic-opening-notice","title":"A Clinic Opening Notice","situation":"clinic-hours-and-holiday-change","readingText":"Fictional practice notice. Cedar Clinic opens at 08:30 from Monday to Friday. On Saturday, the doors open at 09:00. Sunday hours run from 10:00 until 13:00. On Monday, 25 May 2026, the clinic opens at 10:00. This later opening applies only on that date. Regular weekday opening returns on Tuesday, 26 May. The service desk closes at 17:00 on weekdays. Saturday closing time is 12:00. Updated hours are posted beside the main entrance. Visitors can ask the front desk about opening hours.","questions":[{"questionText":"When does the clinic open on weekdays?","knowledgePoint":"weekday_opening_time","difficulty":"A2","options":[{"text":"08:30","isCorrect":true},{"text":"09:00","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"12:00","isCorrect":false}],"correctAnswer":"08:30","evidenceExcerpt":"Cedar Clinic opens at 08:30 from Monday to Friday.","explanation":"Cedar Clinic opens at 08:30 from Monday to Friday."},{"questionText":"On which days does it open at 08:30?","knowledgePoint":"weekday_opening_days","difficulty":"A2","options":[{"text":"Tuesday to Saturday","isCorrect":false},{"text":"Monday to Friday","isCorrect":true},{"text":"Saturday and Sunday","isCorrect":false},{"text":"Monday and Sunday","isCorrect":false}],"correctAnswer":"Monday to Friday","evidenceExcerpt":"Cedar Clinic opens at 08:30 from Monday to Friday.","explanation":"Cedar Clinic opens at 08:30 from Monday to Friday."},{"questionText":"What time do the doors open on Saturday?","knowledgePoint":"saturday_opening_time","difficulty":"A2","options":[{"text":"08:30","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"09:00","isCorrect":true},{"text":"13:00","isCorrect":false}],"correctAnswer":"09:00","evidenceExcerpt":"On Saturday, the doors open at 09:00.","explanation":"On Saturday, the doors open at 09:00."},{"questionText":"When do Sunday hours finish?","knowledgePoint":"sunday_closing_time","difficulty":"A2","options":[{"text":"12:00","isCorrect":false},{"text":"13:00","isCorrect":true},{"text":"17:00","isCorrect":false},{"text":"18:00","isCorrect":false}],"correctAnswer":"13:00","evidenceExcerpt":"Sunday hours run from 10:00 until 13:00.","explanation":"Sunday hours run from 10:00 until 13:00."},{"questionText":"On which date does the clinic open later?","knowledgePoint":"special_opening_date","difficulty":"A2","options":[{"text":"Monday, 18 May 2026","isCorrect":false},{"text":"Friday, 15 May 2026","isCorrect":false},{"text":"Monday, 25 May 2026","isCorrect":true},{"text":"Tuesday, 26 May 2026","isCorrect":false}],"correctAnswer":"Monday, 25 May 2026","evidenceExcerpt":"On Monday, 25 May 2026, the clinic opens at 10:00.","explanation":"On Monday, 25 May 2026, the clinic opens at 10:00."},{"questionText":"What time does it open on 25 May?","knowledgePoint":"special_opening_time","difficulty":"A2","options":[{"text":"08:30","isCorrect":false},{"text":"09:00","isCorrect":false},{"text":"10:00","isCorrect":true},{"text":"12:00","isCorrect":false}],"correctAnswer":"10:00","evidenceExcerpt":"On Monday, 25 May 2026, the clinic opens at 10:00.","explanation":"On Monday, 25 May 2026, the clinic opens at 10:00."},{"questionText":"How long does the later opening apply?","knowledgePoint":"change_scope","difficulty":"A2","options":[{"text":"Every Monday","isCorrect":false},{"text":"Only on that date","isCorrect":true},{"text":"Every weekday","isCorrect":false},{"text":"The whole month","isCorrect":false}],"correctAnswer":"Only on that date","evidenceExcerpt":"This later opening applies only on that date.","explanation":"This later opening applies only on that date."},{"questionText":"When does the service desk close on weekdays?","knowledgePoint":"weekday_closing_time","difficulty":"A2","options":[{"text":"13:00","isCorrect":false},{"text":"16:00","isCorrect":false},{"text":"17:00","isCorrect":true},{"text":"18:00","isCorrect":false}],"correctAnswer":"17:00","evidenceExcerpt":"The service desk closes at 17:00 on weekdays.","explanation":"The service desk closes at 17:00 on weekdays."},{"questionText":"What time does the clinic close on Saturday?","knowledgePoint":"saturday_closing_time","difficulty":"A2","options":[{"text":"12:00","isCorrect":true},{"text":"13:00","isCorrect":false},{"text":"17:00","isCorrect":false},{"text":"18:00","isCorrect":false}],"correctAnswer":"12:00","evidenceExcerpt":"Saturday closing time is 12:00.","explanation":"Saturday closing time is 12:00."},{"questionText":"Where are the updated hours posted?","knowledgePoint":"updated_hours_location","difficulty":"A2","options":[{"text":"Inside Oak Hall","isCorrect":false},{"text":"Beside the main entrance","isCorrect":true},{"text":"At the service desk","isCorrect":false},{"text":"Near the library door","isCorrect":false}],"correctAnswer":"Beside the main entrance","evidenceExcerpt":"Updated hours are posted beside the main entrance.","explanation":"Updated hours are posted beside the main entrance."}]},{"lessonId":"community-health-event","title":"A Community Health Event Flyer","situation":"community-event-registration","readingText":"Fictional practice notice. The Riverside Community Health Fair welcomes local adults and children. It takes place on Sunday, 24 May 2026, from 11:00 to 14:00. The fair uses the Oak Hall meeting room. Entry is free for every visitor. Families can register at the community desk before Thursday, 21 May 2026. The desk is open from 10:00 to 15:00 on weekdays. A welcome talk starts at 11:30. Visitors may bring one family member. The event finishes at 14:00. A printed timetable is beside the hall door. The library entrance leads to Oak Hall.","questions":[{"questionText":"What is the event called?","knowledgePoint":"event_name","difficulty":"A2","options":[{"text":"Riverside Community Health Fair","isCorrect":true},{"text":"Oak Hall Open Day","isCorrect":false},{"text":"Cedar Clinic Fair","isCorrect":false},{"text":"Garden Lane Event","isCorrect":false}],"correctAnswer":"Riverside Community Health Fair","evidenceExcerpt":"The Riverside Community Health Fair welcomes local adults and children.","explanation":"The Riverside Community Health Fair welcomes local adults and children."},{"questionText":"Who is welcome at the fair?","knowledgePoint":"event_audience","difficulty":"A2","options":[{"text":"Only clinic staff","isCorrect":false},{"text":"Local adults and children","isCorrect":true},{"text":"Only people from Oak Hall","isCorrect":false},{"text":"Only families with children","isCorrect":false}],"correctAnswer":"Local adults and children","evidenceExcerpt":"The Riverside Community Health Fair welcomes local adults and children.","explanation":"The Riverside Community Health Fair welcomes local adults and children."},{"questionText":"On what date is the fair?","knowledgePoint":"event_date","difficulty":"A2","options":[{"text":"Thursday, 21 May 2026","isCorrect":false},{"text":"Sunday, 24 May 2026","isCorrect":true},{"text":"Monday, 25 May 2026","isCorrect":false},{"text":"Thursday, 28 May 2026","isCorrect":false}],"correctAnswer":"Sunday, 24 May 2026","evidenceExcerpt":"It takes place on Sunday, 24 May 2026, from 11:00 to 14:00.","explanation":"It takes place on Sunday, 24 May 2026, from 11:00 to 14:00."},{"questionText":"What are the fair's hours?","knowledgePoint":"event_hours","difficulty":"A2","options":[{"text":"10:00 to 15:00","isCorrect":false},{"text":"11:00 to 14:00","isCorrect":true},{"text":"11:30 to 14:00","isCorrect":false},{"text":"09:00 to 12:00","isCorrect":false}],"correctAnswer":"11:00 to 14:00","evidenceExcerpt":"It takes place on Sunday, 24 May 2026, from 11:00 to 14:00.","explanation":"It takes place on Sunday, 24 May 2026, from 11:00 to 14:00."},{"questionText":"Which room does the fair use?","knowledgePoint":"event_location","difficulty":"A2","options":[{"text":"Room 2","isCorrect":false},{"text":"The community desk","isCorrect":false},{"text":"The Oak Hall meeting room","isCorrect":true},{"text":"The library entrance","isCorrect":false}],"correctAnswer":"The Oak Hall meeting room","evidenceExcerpt":"The fair uses the Oak Hall meeting room.","explanation":"The fair uses the Oak Hall meeting room."},{"questionText":"How much does entry cost?","knowledgePoint":"entry_cost","difficulty":"A2","options":[{"text":"It is free for every visitor","isCorrect":true},{"text":"It costs ten pounds","isCorrect":false},{"text":"It is free for children only","isCorrect":false},{"text":"Visitors pay at the desk","isCorrect":false}],"correctAnswer":"It is free for every visitor","evidenceExcerpt":"Entry is free for every visitor.","explanation":"Entry is free for every visitor."},{"questionText":"Where can families register?","knowledgePoint":"registration_location","difficulty":"A2","options":[{"text":"At the hall door","isCorrect":false},{"text":"At the community desk","isCorrect":true},{"text":"At the clinic entrance","isCorrect":false},{"text":"At the library desk","isCorrect":false}],"correctAnswer":"At the community desk","evidenceExcerpt":"Families can register at the community desk before Thursday, 21 May 2026.","explanation":"Families can register at the community desk before Thursday, 21 May 2026."},{"questionText":"By when should families register?","knowledgePoint":"registration_deadline","difficulty":"A2","options":[{"text":"Before Monday, 25 May","isCorrect":false},{"text":"Before Thursday, 21 May 2026","isCorrect":true},{"text":"After Sunday, 24 May","isCorrect":false},{"text":"Before Friday, 15 May","isCorrect":false}],"correctAnswer":"Before Thursday, 21 May 2026","evidenceExcerpt":"Families can register at the community desk before Thursday, 21 May 2026.","explanation":"Families can register at the community desk before Thursday, 21 May 2026."},{"questionText":"When is the community desk open on weekdays?","knowledgePoint":"registration_desk_hours","difficulty":"A2","options":[{"text":"09:00 to 16:00","isCorrect":false},{"text":"10:00 to 15:00","isCorrect":true},{"text":"11:00 to 14:00","isCorrect":false},{"text":"10:00 to 18:00","isCorrect":false}],"correctAnswer":"10:00 to 15:00","evidenceExcerpt":"The desk is open from 10:00 to 15:00 on weekdays.","explanation":"The desk is open from 10:00 to 15:00 on weekdays."},{"questionText":"When does the welcome talk start?","knowledgePoint":"welcome_talk_time","difficulty":"A2","options":[{"text":"11:00","isCorrect":false},{"text":"11:30","isCorrect":true},{"text":"14:00","isCorrect":false},{"text":"15:00","isCorrect":false}],"correctAnswer":"11:30","evidenceExcerpt":"A welcome talk starts at 11:30.","explanation":"A welcome talk starts at 11:30."}]},{"lessonId":"service-counter-hours","title":"A Pharmacy Service Counter Notice","situation":"service-counter-opening-hours","readingText":"Fictional practice notice. Green Street Pharmacy's service counter opens at 09:00 from Monday to Friday. Weekday counter service ends at 18:00. On Saturday, the counter opens at 10:00. It closes at 14:00 on Saturday. The counter is closed on Sunday. On Thursday, 28 May 2026, it closes at 16:00. This early closing applies only on that date. The information notice is beside the front entrance. A paper copy lists the weekly counter hours. Visitors can ask staff about service-counter opening times. The entrance faces Oak Street.","questions":[{"questionText":"When does the counter open on weekdays?","knowledgePoint":"weekday_counter_opening","difficulty":"A2","options":[{"text":"08:30","isCorrect":false},{"text":"09:00","isCorrect":true},{"text":"10:00","isCorrect":false},{"text":"16:00","isCorrect":false}],"correctAnswer":"09:00","evidenceExcerpt":"Green Street Pharmacy's service counter opens at 09:00 from Monday to Friday.","explanation":"Green Street Pharmacy's service counter opens at 09:00 from Monday to Friday."},{"questionText":"When does weekday counter service end?","knowledgePoint":"weekday_counter_closing","difficulty":"A2","options":[{"text":"14:00","isCorrect":false},{"text":"16:00","isCorrect":false},{"text":"18:00","isCorrect":true},{"text":"19:00","isCorrect":false}],"correctAnswer":"18:00","evidenceExcerpt":"Weekday counter service ends at 18:00.","explanation":"Weekday counter service ends at 18:00."},{"questionText":"On which days does the counter open at 09:00?","knowledgePoint":"weekday_counter_days","difficulty":"A2","options":[{"text":"Monday to Friday","isCorrect":true},{"text":"Tuesday to Saturday","isCorrect":false},{"text":"Saturday and Sunday","isCorrect":false},{"text":"Monday and Sunday","isCorrect":false}],"correctAnswer":"Monday to Friday","evidenceExcerpt":"Green Street Pharmacy's service counter opens at 09:00 from Monday to Friday.","explanation":"Green Street Pharmacy's service counter opens at 09:00 from Monday to Friday."},{"questionText":"What time does the counter open on Saturday?","knowledgePoint":"saturday_counter_opening","difficulty":"A2","options":[{"text":"09:00","isCorrect":false},{"text":"10:00","isCorrect":true},{"text":"14:00","isCorrect":false},{"text":"18:00","isCorrect":false}],"correctAnswer":"10:00","evidenceExcerpt":"On Saturday, the counter opens at 10:00.","explanation":"On Saturday, the counter opens at 10:00."},{"questionText":"What time does it close on Saturday?","knowledgePoint":"saturday_counter_closing","difficulty":"A2","options":[{"text":"12:00","isCorrect":false},{"text":"13:00","isCorrect":false},{"text":"14:00","isCorrect":true},{"text":"16:00","isCorrect":false}],"correctAnswer":"14:00","evidenceExcerpt":"It closes at 14:00 on Saturday.","explanation":"It closes at 14:00 on Saturday."},{"questionText":"Is the counter open on Sunday?","knowledgePoint":"sunday_counter_status","difficulty":"A2","options":[{"text":"Yes, until 14:00","isCorrect":false},{"text":"Yes, from 10:00","isCorrect":false},{"text":"No, it is closed","isCorrect":true},{"text":"Only in the morning","isCorrect":false}],"correctAnswer":"No, it is closed","evidenceExcerpt":"The counter is closed on Sunday.","explanation":"The counter is closed on Sunday."},{"questionText":"On which date does the counter close early?","knowledgePoint":"special_closing_date","difficulty":"A2","options":[{"text":"Monday, 25 May 2026","isCorrect":false},{"text":"Thursday, 28 May 2026","isCorrect":true},{"text":"Sunday, 24 May 2026","isCorrect":false},{"text":"Friday, 15 May 2026","isCorrect":false}],"correctAnswer":"Thursday, 28 May 2026","evidenceExcerpt":"On Thursday, 28 May 2026, it closes at 16:00.","explanation":"On Thursday, 28 May 2026, it closes at 16:00."},{"questionText":"What time does it close on 28 May?","knowledgePoint":"special_closing_time","difficulty":"A2","options":[{"text":"14:00","isCorrect":false},{"text":"16:00","isCorrect":true},{"text":"17:00","isCorrect":false},{"text":"18:00","isCorrect":false}],"correctAnswer":"16:00","evidenceExcerpt":"On Thursday, 28 May 2026, it closes at 16:00.","explanation":"On Thursday, 28 May 2026, it closes at 16:00."},{"questionText":"How long does the early closing apply?","knowledgePoint":"special_closing_scope","difficulty":"A2","options":[{"text":"Every Thursday","isCorrect":false},{"text":"Only on that date","isCorrect":true},{"text":"Every weekday","isCorrect":false},{"text":"The whole week","isCorrect":false}],"correctAnswer":"Only on that date","evidenceExcerpt":"This early closing applies only on that date.","explanation":"This early closing applies only on that date."},{"questionText":"Where is the information notice?","knowledgePoint":"notice_location","difficulty":"A2","options":[{"text":"Beside the front entrance","isCorrect":true},{"text":"Inside Oak Hall","isCorrect":false},{"text":"Near the library desk","isCorrect":false},{"text":"On the Garden Lane door","isCorrect":false}],"correctAnswer":"Beside the front entrance","evidenceExcerpt":"The information notice is beside the front entrance.","explanation":"The information notice is beside the front entrance."}]}]}$a2_reading_topic_nine_payload$::jsonb;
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

    PERFORM 1 FROM topics t
    WHERE t.course_id=v_course_id
    ORDER BY t.order_index
    FOR SHARE;
    SELECT count(*) INTO v_source_topic_count
    FROM topics t WHERE t.course_id=v_course_id;
    IF v_source_topic_count <> 8 THEN
        RAISE EXCEPTION 'Topics 1 to 8 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans'),
                (5,'Shopping and Product Information'),
                (6,'Food, Menus, and Recipes'),
                (7,'Homes and Neighbourhoods'),
                (8,'Study and Work Texts')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 8 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 8 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 8 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans'),
            (5,'Shopping and Product Information'),
            (6,'Food, Menus, and Recipes'),
            (7,'Homes and Neighbourhoods'),
            (8,'Study and Work Texts')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 8 THEN
        RAISE EXCEPTION 'Topics 1 to 8 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_nine_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=9;
    IF v_topic_nine_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=9
    ) THEN
        RAISE EXCEPTION 'Topic nine must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index=10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=10
    ) THEN
        RAISE EXCEPTION 'Future topic ten rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 9 THEN
        RAISE EXCEPTION 'Only topic order 9 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,9)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,9)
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
END $a2_reading_topic_nine$;
COMMIT;
