-- Review-only append for Study and Work Texts topic 8; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_eight$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_eight_count INTEGER;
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
    v_payload JSONB := $a2_reading_topic_eight_payload${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"study-work-texts","topicName":"Study and Work Texts","topicOrder":8,"lessons":[{"lessonId":"class-notice","title":"A Class Notice","situation":"class-room-change-notice","readingText":"Fictional practice notice for Pine Hill Study Club.\nAll learners in the Tuesday English class should read this update.\nOn 12 May, class begins at 10:30, not 10:00.\nMeet in Room 4 instead of Room 2.\nPlease go directly to Room 4.\nThe change is only for 12 May.\nNext Tuesday, class returns to Room 2 at 10:00.\nBring your notebook and arrive five minutes early.\nAsk Mina at the front desk if you cannot find the new room.","questions":[{"questionText":"Who should read the update?","knowledgePoint":"audience","difficulty":"A2","options":[{"text":"The teachers at Pine Hill","isCorrect":false},{"text":"All learners in the Tuesday English class","isCorrect":true},{"text":"Visitors to the front desk","isCorrect":false},{"text":"Learners in every study club","isCorrect":false}],"correctAnswer":"All learners in the Tuesday English class","evidenceExcerpt":"All learners in the Tuesday English class should read this update.","explanation":"The notice says: All learners in the Tuesday English class should read this update."},{"questionText":"On which date does the changed class meet?","knowledgePoint":"class_date","difficulty":"A2","options":[{"text":"Next Tuesday","isCorrect":false},{"text":"10 May","isCorrect":false},{"text":"12 May","isCorrect":true},{"text":"Every Tuesday","isCorrect":false}],"correctAnswer":"12 May","evidenceExcerpt":"On 12 May, class begins at 10:30, not 10:00.","explanation":"The notice says: On 12 May, class begins at 10:30, not 10:00."},{"questionText":"What time does class begin on 12 May?","knowledgePoint":"new_start_time","difficulty":"A2","options":[{"text":"10:00","isCorrect":false},{"text":"10:15","isCorrect":false},{"text":"10:45","isCorrect":false},{"text":"10:30","isCorrect":true}],"correctAnswer":"10:30","evidenceExcerpt":"On 12 May, class begins at 10:30, not 10:00.","explanation":"The notice says: On 12 May, class begins at 10:30, not 10:00."},{"questionText":"Which room should learners use on 12 May?","knowledgePoint":"new_room","difficulty":"A2","options":[{"text":"Room 4","isCorrect":true},{"text":"Room 2","isCorrect":false},{"text":"Room 10","isCorrect":false},{"text":"The front desk","isCorrect":false}],"correctAnswer":"Room 4","evidenceExcerpt":"Meet in Room 4 instead of Room 2.","explanation":"The notice says: Meet in Room 4 instead of Room 2."},{"questionText":"What time did the class usually begin?","knowledgePoint":"original_start_time","difficulty":"A2","options":[{"text":"10:30","isCorrect":false},{"text":"10:00","isCorrect":true},{"text":"9:30","isCorrect":false},{"text":"11:00","isCorrect":false}],"correctAnswer":"10:00","evidenceExcerpt":"On 12 May, class begins at 10:30, not 10:00.","explanation":"The notice says: On 12 May, class begins at 10:30, not 10:00."},{"questionText":"Which room will the class use next Tuesday?","knowledgePoint":"next_week_room","difficulty":"A2","options":[{"text":"Room 4","isCorrect":false},{"text":"Room 10","isCorrect":false},{"text":"Room 2","isCorrect":true},{"text":"The front desk","isCorrect":false}],"correctAnswer":"Room 2","evidenceExcerpt":"Next Tuesday, class returns to Room 2 at 10:00.","explanation":"The notice says: Next Tuesday, class returns to Room 2 at 10:00."},{"questionText":"How early should learners arrive?","knowledgePoint":"early_arrival","difficulty":"A2","options":[{"text":"Ten minutes early","isCorrect":false},{"text":"Five minutes early","isCorrect":true},{"text":"At 10:30","isCorrect":false},{"text":"Fifteen minutes early","isCorrect":false}],"correctAnswer":"Five minutes early","evidenceExcerpt":"Bring your notebook and arrive five minutes early.","explanation":"The notice says: Bring your notebook and arrive five minutes early."},{"questionText":"What should learners bring?","knowledgePoint":"materials","difficulty":"A2","options":[{"text":"A notebook","isCorrect":true},{"text":"A pencil case","isCorrect":false},{"text":"A map","isCorrect":false},{"text":"A book for Mina","isCorrect":false}],"correctAnswer":"A notebook","evidenceExcerpt":"Bring your notebook and arrive five minutes early.","explanation":"The notice says: Bring your notebook and arrive five minutes early."},{"questionText":"Who can help if a learner cannot find the new room?","knowledgePoint":"help_contact","difficulty":"A2","options":[{"text":"The class teacher","isCorrect":false},{"text":"A visitor","isCorrect":false},{"text":"Mina at the front desk","isCorrect":true},{"text":"A learner in Room 2","isCorrect":false}],"correctAnswer":"Mina at the front desk","evidenceExcerpt":"Ask Mina at the front desk if you cannot find the new room.","explanation":"The notice says: Ask Mina at the front desk if you cannot find the new room."},{"questionText":"How long does the room change last?","knowledgePoint":"scope_of_change","difficulty":"A2","options":[{"text":"Every Tuesday","isCorrect":false},{"text":"Only 12 May","isCorrect":true},{"text":"All of May","isCorrect":false},{"text":"Until 10:00","isCorrect":false}],"correctAnswer":"Only 12 May","evidenceExcerpt":"The change is only for 12 May.","explanation":"The notice says: The change is only for 12 May."}]},{"lessonId":"homework-instructions","title":"Homework Instructions","situation":"homework-task-and-deadline","readingText":"Fictional practice instructions for the Green Street English class.\nMake a short page about a place you like in your town.\nWrite five sentences and add one small drawing.\nUse your class notebook and a pencil.\nColoured pencils are optional.\nBring the finished page to class on Thursday, 21 May.\nGive it to teacher Noor before class starts at 9:15.\nYou may work alone or with a partner.\nIf you miss class, use the blue folder at the front desk.\nLeave the page there by 9:15 on Friday, 22 May.\nPut your name on the first line.","questions":[{"questionText":"What should learners make?","knowledgePoint":"task","difficulty":"A2","options":[{"text":"A page about a place you like in your town","isCorrect":true},{"text":"A map of the school","isCorrect":false},{"text":"A letter to teacher Noor","isCorrect":false},{"text":"A list of five class names","isCorrect":false}],"correctAnswer":"A page about a place you like in your town","evidenceExcerpt":"Make a short page about a place you like in your town.","explanation":"The instructions say: Make a short page about a place you like in your town."},{"questionText":"How many sentences should the page have?","knowledgePoint":"sentence_count","difficulty":"A2","options":[{"text":"Four","isCorrect":false},{"text":"Six","isCorrect":false},{"text":"Five","isCorrect":true},{"text":"Eight","isCorrect":false}],"correctAnswer":"Five","evidenceExcerpt":"Write five sentences and add one small drawing.","explanation":"The instructions say: Write five sentences and add one small drawing."},{"questionText":"What else should learners add?","knowledgePoint":"added_material","difficulty":"A2","options":[{"text":"One small drawing","isCorrect":true},{"text":"A second page","isCorrect":false},{"text":"A photo of the teacher","isCorrect":false},{"text":"A long story","isCorrect":false}],"correctAnswer":"One small drawing","evidenceExcerpt":"Write five sentences and add one small drawing.","explanation":"The instructions say: Write five sentences and add one small drawing."},{"questionText":"Which two things should learners use?","knowledgePoint":"required_materials","difficulty":"A2","options":[{"text":"A class notebook and a pencil","isCorrect":true},{"text":"A folder and a ruler","isCorrect":false},{"text":"A map and a pen","isCorrect":false},{"text":"A book and a bag","isCorrect":false}],"correctAnswer":"A class notebook and a pencil","evidenceExcerpt":"Use your class notebook and a pencil.","explanation":"The instructions say: Use your class notebook and a pencil."},{"questionText":"Which item is optional?","knowledgePoint":"optional_material","difficulty":"A2","options":[{"text":"The class notebook","isCorrect":false},{"text":"The pencil","isCorrect":false},{"text":"The drawing","isCorrect":false},{"text":"Coloured pencils","isCorrect":true}],"correctAnswer":"Coloured pencils","evidenceExcerpt":"Coloured pencils are optional.","explanation":"The instructions say: Coloured pencils are optional."},{"questionText":"When is the page due in class?","knowledgePoint":"deadline","difficulty":"A2","options":[{"text":"Wednesday, 20 May","isCorrect":false},{"text":"Thursday, 21 May","isCorrect":true},{"text":"Friday, 22 May","isCorrect":false},{"text":"Monday, 25 May","isCorrect":false}],"correctAnswer":"Thursday, 21 May","evidenceExcerpt":"Bring the finished page to class on Thursday, 21 May.","explanation":"The instructions say: Bring the finished page to class on Thursday, 21 May."},{"questionText":"What should learners do with the finished page?","knowledgePoint":"submission_action","difficulty":"A2","options":[{"text":"Give it to teacher Noor","isCorrect":true},{"text":"Put it in Room 4","isCorrect":false},{"text":"Send it to a partner","isCorrect":false},{"text":"Leave it on the bus","isCorrect":false}],"correctAnswer":"Give it to teacher Noor","evidenceExcerpt":"Give it to teacher Noor before class starts at 9:15.","explanation":"The instructions say: Give it to teacher Noor before class starts at 9:15."},{"questionText":"By what time should learners give it to Noor?","knowledgePoint":"submission_time","difficulty":"A2","options":[{"text":"After class at 10:00","isCorrect":false},{"text":"Before class starts at 9:15","isCorrect":true},{"text":"At 12:00","isCorrect":false},{"text":"Before Friday morning","isCorrect":false}],"correctAnswer":"Before class starts at 9:15","evidenceExcerpt":"Give it to teacher Noor before class starts at 9:15.","explanation":"The instructions say: Give it to teacher Noor before class starts at 9:15."},{"questionText":"Where can a learner leave the page if they miss class?","knowledgePoint":"alternative_location","difficulty":"A2","options":[{"text":"The blue folder at the front desk","isCorrect":true},{"text":"The desk in Room 2","isCorrect":false},{"text":"The teacher's home","isCorrect":false},{"text":"A table by the front door","isCorrect":false}],"correctAnswer":"The blue folder at the front desk","evidenceExcerpt":"If you miss class, use the blue folder at the front desk.","explanation":"The instructions say: If you miss class, use the blue folder at the front desk."},{"questionText":"When should the page be left in the folder?","knowledgePoint":"alternative_deadline","difficulty":"A2","options":[{"text":"By 9:15 on Friday, 22 May","isCorrect":true},{"text":"By 9:15 on Thursday, 21 May","isCorrect":false},{"text":"After class on Monday, 25 May","isCorrect":false},{"text":"At 10:00 on Friday, 22 May","isCorrect":false}],"correctAnswer":"By 9:15 on Friday, 22 May","evidenceExcerpt":"Leave the page there by 9:15 on Friday, 22 May.","explanation":"The instructions say: Leave the page there by 9:15 on Friday, 22 May."}]},{"lessonId":"team-message-at-work","title":"A Team Message at Work","situation":"routine-task-sequence","readingText":"Fictional practice team message from team lead Sam at Maple Print Room.\nOn Monday, prepare 12 welcome packs for the afternoon visitors.\nFirst, put one schedule and one pen in each folder.\nThen, check that every folder has the same two items.\nAfter the check, place the packs on the table by the front door.\nLee will print the schedules, and Jo will bring the pens.\nFinish by 14:00, before the visitors arrive at 14:30.\nTell Sam when the packs are ready.","questions":[{"questionText":"Who sent the team message?","knowledgePoint":"sender","difficulty":"A2","options":[{"text":"Lee","isCorrect":false},{"text":"Jo","isCorrect":false},{"text":"A visitor","isCorrect":false},{"text":"Team lead Sam","isCorrect":true}],"correctAnswer":"Team lead Sam","evidenceExcerpt":"Fictional practice team message from team lead Sam at Maple Print Room.","explanation":"The message says: Fictional practice team message from team lead Sam at Maple Print Room."},{"questionText":"What should the team prepare?","knowledgePoint":"assignment","difficulty":"A2","options":[{"text":"12 welcome packs","isCorrect":true},{"text":"12 lunch boxes","isCorrect":false},{"text":"Four new tables","isCorrect":false},{"text":"A room for Lee","isCorrect":false}],"correctAnswer":"12 welcome packs","evidenceExcerpt":"On Monday, prepare 12 welcome packs for the afternoon visitors.","explanation":"The message says: On Monday, prepare 12 welcome packs for the afternoon visitors."},{"questionText":"When should the team prepare the packs?","knowledgePoint":"task_day","difficulty":"A2","options":[{"text":"On Tuesday","isCorrect":false},{"text":"On Monday","isCorrect":true},{"text":"On Friday","isCorrect":false},{"text":"On Sunday","isCorrect":false}],"correctAnswer":"On Monday","evidenceExcerpt":"On Monday, prepare 12 welcome packs for the afternoon visitors.","explanation":"The message says: On Monday, prepare 12 welcome packs for the afternoon visitors."},{"questionText":"What should the team put in each folder first?","knowledgePoint":"first_step","difficulty":"A2","options":[{"text":"Put one schedule and one pen in each folder","isCorrect":true},{"text":"Two schedules and one book","isCorrect":false},{"text":"One map and two pens","isCorrect":false},{"text":"A name card and a key","isCorrect":false}],"correctAnswer":"Put one schedule and one pen in each folder","evidenceExcerpt":"First, put one schedule and one pen in each folder.","explanation":"The message says: First, put one schedule and one pen in each folder."},{"questionText":"What should the team do next?","knowledgePoint":"next_step","difficulty":"A2","options":[{"text":"Give the packs to visitors","isCorrect":false},{"text":"Call the front desk","isCorrect":false},{"text":"Check every folder has the same two items","isCorrect":true},{"text":"Print a new room list","isCorrect":false}],"correctAnswer":"Check every folder has the same two items","evidenceExcerpt":"Then, check that every folder has the same two items.","explanation":"The message says: Then, check that every folder has the same two items."},{"questionText":"What should happen after the check?","knowledgePoint":"after_check","difficulty":"A2","options":[{"text":"Place the packs on the table by the front door","isCorrect":true},{"text":"Take the folders to Room 6","isCorrect":false},{"text":"Ask Jo to print the schedules","isCorrect":false},{"text":"Leave the packs in the store room","isCorrect":false}],"correctAnswer":"Place the packs on the table by the front door","evidenceExcerpt":"After the check, place the packs on the table by the front door.","explanation":"The message says: After the check, place the packs on the table by the front door."},{"questionText":"Who will print the schedules?","knowledgePoint":"schedule_owner","difficulty":"A2","options":[{"text":"Sam","isCorrect":false},{"text":"Jo","isCorrect":false},{"text":"Lee","isCorrect":true},{"text":"The visitors","isCorrect":false}],"correctAnswer":"Lee","evidenceExcerpt":"Lee will print the schedules, and Jo will bring the pens.","explanation":"The message says: Lee will print the schedules, and Jo will bring the pens."},{"questionText":"Who will bring the pens?","knowledgePoint":"supply_owner","difficulty":"A2","options":[{"text":"Lee","isCorrect":false},{"text":"Jo","isCorrect":true},{"text":"Sam","isCorrect":false},{"text":"The visitors","isCorrect":false}],"correctAnswer":"Jo","evidenceExcerpt":"Lee will print the schedules, and Jo will bring the pens.","explanation":"The message says: Lee will print the schedules, and Jo will bring the pens."},{"questionText":"By what time should the team finish?","knowledgePoint":"finish_time","difficulty":"A2","options":[{"text":"By 14:30","isCorrect":false},{"text":"By 13:30","isCorrect":false},{"text":"By 15:00","isCorrect":false},{"text":"By 14:00","isCorrect":true}],"correctAnswer":"By 14:00","evidenceExcerpt":"Finish by 14:00, before the visitors arrive at 14:30.","explanation":"The message says: Finish by 14:00, before the visitors arrive at 14:30."},{"questionText":"Who should the team tell when the packs are ready?","knowledgePoint":"completion_report","difficulty":"A2","options":[{"text":"The visitors","isCorrect":false},{"text":"The front desk","isCorrect":false},{"text":"Sam","isCorrect":true},{"text":"Lee and Jo's teacher","isCorrect":false}],"correctAnswer":"Sam","evidenceExcerpt":"Tell Sam when the packs are ready.","explanation":"The message says: Tell Sam when the packs are ready."}]},{"lessonId":"course-information-email","title":"A Staff or Course Information Email","situation":"course-policy-and-schedule","readingText":"Fictional practice course information email from River Lane Learning Centre.\nHello A2 learners.\nThe evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6.\nThe course has eight classes.\nLearners can miss one class and read the class notes later.\nPlease tell the course desk before 12:00 on the day if you cannot come.\nA new learner may join after the first class by asking the desk.\nThere is no test at the end of this course.\nThe next course begins on 3 June.\nFor questions, reply to this email.","questions":[{"questionText":"On which days does the course meet?","knowledgePoint":"course_days","difficulty":"A2","options":[{"text":"Monday and Wednesday","isCorrect":true},{"text":"Tuesday and Thursday","isCorrect":false},{"text":"Wednesday and Friday","isCorrect":false},{"text":"Saturday and Sunday","isCorrect":false}],"correctAnswer":"Monday and Wednesday","evidenceExcerpt":"The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6.","explanation":"The email says: The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6."},{"questionText":"What time does the evening course start?","knowledgePoint":"course_start_time","difficulty":"A2","options":[{"text":"17:00","isCorrect":false},{"text":"18:00","isCorrect":true},{"text":"18:30","isCorrect":false},{"text":"19:00","isCorrect":false}],"correctAnswer":"18:00","evidenceExcerpt":"The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6.","explanation":"The email says: The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6."},{"questionText":"In which room does the course meet?","knowledgePoint":"course_room","difficulty":"A2","options":[{"text":"Room 4","isCorrect":false},{"text":"Room 2","isCorrect":false},{"text":"Room 6","isCorrect":true},{"text":"Room 8","isCorrect":false}],"correctAnswer":"Room 6","evidenceExcerpt":"The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6.","explanation":"The email says: The evening English course meets on Monday and Wednesday, from 18:00 to 19:00, in Room 6."},{"questionText":"How many classes are in the course?","knowledgePoint":"class_count","difficulty":"A2","options":[{"text":"Six","isCorrect":false},{"text":"Seven","isCorrect":false},{"text":"Ten","isCorrect":false},{"text":"Eight","isCorrect":true}],"correctAnswer":"Eight","evidenceExcerpt":"The course has eight classes.","explanation":"The email says: The course has eight classes."},{"questionText":"What can learners do if they miss one class?","knowledgePoint":"absence_action","difficulty":"A2","options":[{"text":"Read the class notes later","isCorrect":true},{"text":"Join a different course","isCorrect":false},{"text":"Take a test that day","isCorrect":false},{"text":"Ask for a new room","isCorrect":false}],"correctAnswer":"Read the class notes later","evidenceExcerpt":"Learners can miss one class and read the class notes later.","explanation":"The email says: Learners can miss one class and read the class notes later."},{"questionText":"When should a learner tell the course desk about an absence?","knowledgePoint":"absence_notice_deadline","difficulty":"A2","options":[{"text":"After the class","isCorrect":false},{"text":"Before 12:00 on that day","isCorrect":true},{"text":"Before the next Monday","isCorrect":false},{"text":"At 18:00 the next day","isCorrect":false}],"correctAnswer":"Before 12:00 on that day","evidenceExcerpt":"Please tell the course desk before 12:00 on the day if you cannot come.","explanation":"The email says: Please tell the course desk before 12:00 on the day if you cannot come."},{"questionText":"How may a new learner join after the first class?","knowledgePoint":"new_learner_process","difficulty":"A2","options":[{"text":"By asking the desk","isCorrect":true},{"text":"By calling Sam at work","isCorrect":false},{"text":"By taking a test","isCorrect":false},{"text":"By waiting until 3 June","isCorrect":false}],"correctAnswer":"By asking the desk","evidenceExcerpt":"A new learner may join after the first class by asking the desk.","explanation":"The email says: A new learner may join after the first class by asking the desk."},{"questionText":"Is there a test at the end of the course?","knowledgePoint":"end_assessment","difficulty":"A2","options":[{"text":"Yes, there is one test","isCorrect":false},{"text":"There are two tests","isCorrect":false},{"text":"There is no test","isCorrect":true},{"text":"The email does not say","isCorrect":false}],"correctAnswer":"There is no test","evidenceExcerpt":"There is no test at the end of this course.","explanation":"The email says: There is no test at the end of this course."},{"questionText":"When does the next course begin?","knowledgePoint":"next_course_date","difficulty":"A2","options":[{"text":"On 1 June","isCorrect":false},{"text":"On 2 June","isCorrect":false},{"text":"On 3 June","isCorrect":true},{"text":"On 8 June","isCorrect":false}],"correctAnswer":"On 3 June","evidenceExcerpt":"The next course begins on 3 June.","explanation":"The email says: The next course begins on 3 June."},{"questionText":"How can learners ask a question?","knowledgePoint":"question_method","difficulty":"A2","options":[{"text":"Reply to this email","isCorrect":true},{"text":"Write on the class door","isCorrect":false},{"text":"Ask a visitor","isCorrect":false},{"text":"Leave a note in Room 2","isCorrect":false}],"correctAnswer":"Reply to this email","evidenceExcerpt":"For questions, reply to this email.","explanation":"The email says: For questions, reply to this email."}]}]}$a2_reading_topic_eight_payload$::jsonb;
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
    IF v_source_topic_count <> 7 THEN
        RAISE EXCEPTION 'Topics 1 to 7 must be the only existing source topics';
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
                (7,'Homes and Neighbourhoods')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 7 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 7 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 7 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans'),
            (5,'Shopping and Product Information'),
            (6,'Food, Menus, and Recipes'),
            (7,'Homes and Neighbourhoods')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 7 THEN
        RAISE EXCEPTION 'Topics 1 to 7 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_eight_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=8;
    IF v_topic_eight_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=8
    ) THEN
        RAISE EXCEPTION 'Topic eight must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 9 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 9 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 8 THEN
        RAISE EXCEPTION 'Only topic order 8 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,8)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,8)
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
END $a2_reading_topic_eight$;
COMMIT;
