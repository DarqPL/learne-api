-- Review-only append for topic 1; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_one$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_revision_number INTEGER;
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
    v_payload JSONB := $learne_a2_reading_payload_23634505253c${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"everyday-messages-and-emails","topicName":"Everyday Messages and Emails","topicOrder":1,"lessons":[{"lessonId":"meeting-a-friend","title":"A message about meeting a friend","situation":"meeting-a-friend","readingText":"Hi Mia, I finish work at four on Friday. Would you like to meet at the bookshop cafe at 4:30? It is beside the library, near the main bus stop. I can stay until six because I need to cook dinner at home. If it rains, let's sit inside by the window. Please reply before Thursday evening so I can tell Sam if we have room. Your friend, Lena.","questions":[{"questionText":"Why did Lena send Mia this message?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To invite Mia to meet","isCorrect":true},{"text":"To ask Mia to cook dinner","isCorrect":false},{"text":"To tell Mia about a new job","isCorrect":false},{"text":"To invite Mia to the library on Thursday","isCorrect":false}],"correctAnswer":"To invite Mia to meet","evidenceExcerpt":"Would you like to meet at the bookshop cafe at 4:30?","explanation":"Lena asks, \"Would you like to meet at the bookshop cafe at 4:30?\", so she is inviting Mia to meet."},{"questionText":"When does Lena suggest meeting?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"At four on Thursday","isCorrect":false},{"text":"At 4:30 on Friday","isCorrect":true},{"text":"At six on Friday","isCorrect":false},{"text":"At 4:30 on Saturday","isCorrect":false}],"correctAnswer":"At 4:30 on Friday","evidenceExcerpt":"I finish work at four on Friday. Would you like to meet at the bookshop cafe at 4:30?","explanation":"Lena says, \"I finish work at four on Friday. Would you like to meet at the bookshop cafe at 4:30?\", so the meeting is Friday at 4:30."},{"questionText":"Where would Lena and Mia meet?","knowledgePoint":"place-detail","difficulty":"A2","options":[{"text":"At the main bus stop","isCorrect":false},{"text":"Inside the library","isCorrect":false},{"text":"At the bookshop cafe","isCorrect":true},{"text":"At Lena's home","isCorrect":false}],"correctAnswer":"At the bookshop cafe","evidenceExcerpt":"meet at the bookshop cafe","explanation":"The suggested meeting place is to \"meet at the bookshop cafe\"."},{"questionText":"How does Lena describe her relationship with Mia?","knowledgePoint":"explicit-detail","difficulty":"A2","options":[{"text":"They work at the same cafe","isCorrect":false},{"text":"They are sisters","isCorrect":false},{"text":"They are classmates","isCorrect":false},{"text":"They are friends","isCorrect":true}],"correctAnswer":"They are friends","evidenceExcerpt":"Your friend, Lena","explanation":"Lena signs off with \"Your friend, Lena\", which shows that she is Mia's friend."},{"questionText":"What is near the bookshop cafe?","knowledgePoint":"place-detail","difficulty":"A2","options":[{"text":"The library and the main bus stop","isCorrect":true},{"text":"Lena's home and a school","isCorrect":false},{"text":"A train station and a cafe","isCorrect":false},{"text":"The bus stop and a bookshop","isCorrect":false}],"correctAnswer":"The library and the main bus stop","evidenceExcerpt":"beside the library, near the main bus stop","explanation":"The cafe is \"beside the library, near the main bus stop\"."},{"questionText":"How long can Lena stay with Mia?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"Until 4:30","isCorrect":false},{"text":"Until six","isCorrect":true},{"text":"Until Thursday evening","isCorrect":false},{"text":"Until seven","isCorrect":false}],"correctAnswer":"Until six","evidenceExcerpt":"I can stay until six","explanation":"Lena writes, \"I can stay until six\"."},{"questionText":"Why does Lena need to go home by six?","knowledgePoint":"simple-inference","difficulty":"A2","options":[{"text":"She has to catch a bus to work","isCorrect":false},{"text":"She wants to visit Sam","isCorrect":false},{"text":"She needs to cook dinner at home","isCorrect":true},{"text":"She has to meet Mia at the library","isCorrect":false}],"correctAnswer":"She needs to cook dinner at home","evidenceExcerpt":"because I need to cook dinner at home","explanation":"Lena says she can stay until six \"because I need to cook dinner at home\"."},{"questionText":"What will Lena and Mia do if it rains?","knowledgePoint":"condition","difficulty":"A2","options":[{"text":"Wait at the bus stop","isCorrect":false},{"text":"Meet another day","isCorrect":false},{"text":"Go to Lena's home","isCorrect":false},{"text":"Sit inside by the window","isCorrect":true}],"correctAnswer":"Sit inside by the window","evidenceExcerpt":"If it rains, let's sit inside by the window","explanation":"Lena suggests, \"If it rains, let's sit inside by the window\"."},{"questionText":"By when does Lena ask Mia to reply?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"Before Thursday evening","isCorrect":true},{"text":"On Friday morning","isCorrect":false},{"text":"Before six on Friday","isCorrect":false},{"text":"On Saturday evening","isCorrect":false}],"correctAnswer":"Before Thursday evening","evidenceExcerpt":"Please reply before Thursday evening","explanation":"Lena asks Mia to \"Please reply before Thursday evening\"."},{"questionText":"What does Lena plan to do after Mia replies?","knowledgePoint":"next-step","difficulty":"A2","options":[{"text":"Ask the library to stay open","isCorrect":false},{"text":"Cook dinner for Sam","isCorrect":false},{"text":"Tell Sam if they have room","isCorrect":true},{"text":"Ask Sam to meet on Thursday","isCorrect":false}],"correctAnswer":"Tell Sam if they have room","evidenceExcerpt":"so I can tell Sam if we have room","explanation":"Lena wants Mia to reply \"before Thursday evening so I can tell Sam if we have room\"."}]},{"lessonId":"family-visit","title":"An email about a family visit","situation":"family-visit","readingText":"Hello Ben, My sister Rosa is coming to stay with us this weekend. Her train arrives at Central Station at 11:15 on Saturday morning. I will meet her there, then we will take the number 6 bus home. She is staying for two nights and leaves on Monday after breakfast. Could you put clean towels in the small bedroom? Dad will make lunch when we get home. Thanks, Mum.","questions":[{"questionText":"Why does Mum tell Ben about Rosa's visit?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To ask Ben to buy train tickets","isCorrect":false},{"text":"To let Ben know Rosa is coming to stay","isCorrect":true},{"text":"To invite Ben to Central Station for lunch","isCorrect":false},{"text":"To ask Ben to stay with Rosa on Monday","isCorrect":false}],"correctAnswer":"To let Ben know Rosa is coming to stay","evidenceExcerpt":"My sister Rosa is coming to stay with us this weekend","explanation":"Mum lets Ben know that Rosa is coming to stay by writing, \"My sister Rosa is coming to stay with us this weekend\"."},{"questionText":"Who is coming to visit the family?","knowledgePoint":"who-detail","difficulty":"A2","options":[{"text":"Mum's sister Rosa","isCorrect":true},{"text":"Ben's classmate","isCorrect":false},{"text":"Dad's friend","isCorrect":false},{"text":"Mum's brother Rosa","isCorrect":false}],"correctAnswer":"Mum's sister Rosa","evidenceExcerpt":"My sister Rosa is coming","explanation":"Mum writes, \"My sister Rosa is coming\" to visit."},{"questionText":"When does Rosa's train arrive?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"At 11:15 on Saturday morning","isCorrect":true},{"text":"At 11:15 on Sunday morning","isCorrect":false},{"text":"At 11:50 on Saturday morning","isCorrect":false},{"text":"At 11:15 on Monday morning","isCorrect":false}],"correctAnswer":"At 11:15 on Saturday morning","evidenceExcerpt":"at 11:15 on Saturday morning","explanation":"The email says the train arrives \"at 11:15 on Saturday morning\"."},{"questionText":"Where does Rosa's train arrive?","knowledgePoint":"place-detail","difficulty":"A2","options":[{"text":"At the family's home","isCorrect":false},{"text":"At the bus station","isCorrect":false},{"text":"At Central Station","isCorrect":true},{"text":"At the small bedroom","isCorrect":false}],"correctAnswer":"At Central Station","evidenceExcerpt":"arrives at Central Station","explanation":"Rosa's train \"arrives at Central Station\"."},{"questionText":"What does the word \"there\" mean in \"I will meet her there\"?","knowledgePoint":"reference","difficulty":"A2","options":[{"text":"The small bedroom","isCorrect":false},{"text":"Central Station","isCorrect":true},{"text":"The family's home","isCorrect":false},{"text":"The bus","isCorrect":false}],"correctAnswer":"Central Station","evidenceExcerpt":"Her train arrives at Central Station","explanation":"The passage says, \"Her train arrives at Central Station\"; therefore, \"there\" means Central Station."},{"questionText":"How will Mum and Rosa travel home from the station?","knowledgePoint":"transport-detail","difficulty":"A2","options":[{"text":"By train","isCorrect":false},{"text":"By car","isCorrect":false},{"text":"On foot","isCorrect":false},{"text":"By the number 6 bus","isCorrect":true}],"correctAnswer":"By the number 6 bus","evidenceExcerpt":"take the number 6 bus home","explanation":"After the station, they will \"take the number 6 bus home\"."},{"questionText":"How many nights will Rosa stay?","knowledgePoint":"duration-detail","difficulty":"A2","options":[{"text":"Two nights","isCorrect":true},{"text":"One night","isCorrect":false},{"text":"Three nights","isCorrect":false},{"text":"Four nights","isCorrect":false}],"correctAnswer":"Two nights","evidenceExcerpt":"She is staying for two nights","explanation":"Mum says, \"She is staying for two nights\"."},{"questionText":"When will Rosa leave?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"On Saturday before lunch","isCorrect":false},{"text":"On Sunday after breakfast","isCorrect":false},{"text":"On Monday after breakfast","isCorrect":true},{"text":"On Monday before breakfast","isCorrect":false}],"correctAnswer":"On Monday after breakfast","evidenceExcerpt":"leaves on Monday after breakfast","explanation":"The email says Rosa \"leaves on Monday after breakfast\"."},{"questionText":"What does Mum ask Ben to do?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"Make lunch for everyone","isCorrect":false},{"text":"Put clean towels in the small bedroom","isCorrect":true},{"text":"Meet Rosa at Central Station","isCorrect":false},{"text":"Buy a number 6 bus ticket","isCorrect":false}],"correctAnswer":"Put clean towels in the small bedroom","evidenceExcerpt":"put clean towels in the small bedroom","explanation":"Mum asks, \"Could you put clean towels in the small bedroom?\""},{"questionText":"Who will make lunch when they get home?","knowledgePoint":"who-detail","difficulty":"A2","options":[{"text":"Ben","isCorrect":false},{"text":"Rosa","isCorrect":false},{"text":"Mum","isCorrect":false},{"text":"Dad","isCorrect":true}],"correctAnswer":"Dad","evidenceExcerpt":"Dad will make lunch","explanation":"Mum says, \"Dad will make lunch when we get home\"."}]},{"lessonId":"course-task","title":"A classmate's message about a course task","situation":"course-task","readingText":"Hi Omar, Our English class poster is due on Wednesday, not Thursday. Please bring the blue paper and your pictures to the library after class on Tuesday. I will write the title and check the spelling there. We can finish the last part together before 5:00. If you cannot come, send me a message tonight. The teacher wants one poster from our pair. See you, Eva.","questions":[{"questionText":"What project are Eva and Omar doing?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"A short story for the school magazine","isCorrect":false},{"text":"A class timetable","isCorrect":false},{"text":"An English class poster","isCorrect":true},{"text":"A map of the library","isCorrect":false}],"correctAnswer":"An English class poster","evidenceExcerpt":"Our English class poster","explanation":"Eva identifies the project as \"Our English class poster\"."},{"questionText":"When is the poster due?","knowledgePoint":"deadline-detail","difficulty":"A2","options":[{"text":"On Tuesday","isCorrect":false},{"text":"On Wednesday","isCorrect":true},{"text":"On Thursday","isCorrect":false},{"text":"On Friday","isCorrect":false}],"correctAnswer":"On Wednesday","evidenceExcerpt":"due on Wednesday, not Thursday","explanation":"Eva says the poster is \"due on Wednesday, not Thursday\"."},{"questionText":"What should Omar bring?","knowledgePoint":"materials-detail","difficulty":"A2","options":[{"text":"Blue paper and his pictures","isCorrect":true},{"text":"A book and a pen","isCorrect":false},{"text":"A poster and some paint","isCorrect":false},{"text":"His spelling list and a notebook","isCorrect":false}],"correctAnswer":"Blue paper and his pictures","evidenceExcerpt":"bring the blue paper and your pictures","explanation":"Eva asks Omar to \"bring the blue paper and your pictures\"."},{"questionText":"Where will Eva and Omar meet?","knowledgePoint":"place-detail","difficulty":"A2","options":[{"text":"In their classroom","isCorrect":false},{"text":"At Omar's home","isCorrect":false},{"text":"At the teacher's office","isCorrect":false},{"text":"At the library","isCorrect":true}],"correctAnswer":"At the library","evidenceExcerpt":"to the library after class on Tuesday","explanation":"Eva asks Omar to bring the materials \"to the library after class on Tuesday\"."},{"questionText":"When do they plan to work together?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"Before class on Wednesday","isCorrect":false},{"text":"After class on Tuesday","isCorrect":true},{"text":"After school on Thursday","isCorrect":false},{"text":"On Friday morning","isCorrect":false}],"correctAnswer":"After class on Tuesday","evidenceExcerpt":"after class on Tuesday","explanation":"Their plan is to meet \"after class on Tuesday\"."},{"questionText":"What will Eva do at the library?","knowledgePoint":"task-detail","difficulty":"A2","options":[{"text":"Choose the pictures and buy paper","isCorrect":false},{"text":"Ask the teacher to write the poster","isCorrect":false},{"text":"Write the title and check the spelling","isCorrect":true},{"text":"Take the poster home before class","isCorrect":false}],"correctAnswer":"Write the title and check the spelling","evidenceExcerpt":"I will write the title and check the spelling","explanation":"Eva says, \"I will write the title and check the spelling there\"."},{"questionText":"What does the word \"there\" mean in Eva's message?","knowledgePoint":"reference","difficulty":"A2","options":[{"text":"The library","isCorrect":true},{"text":"The classroom","isCorrect":false},{"text":"Omar's home","isCorrect":false},{"text":"The teacher's office","isCorrect":false}],"correctAnswer":"The library","evidenceExcerpt":"to the library after class on Tuesday","explanation":"Eva first says they will go \"to the library after class on Tuesday\", so \"there\" means the library."},{"questionText":"By what time do they hope to finish the last part?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"Before 4:00","isCorrect":false},{"text":"At 5:30","isCorrect":false},{"text":"After 6:00","isCorrect":false},{"text":"Before 5:00","isCorrect":true}],"correctAnswer":"Before 5:00","evidenceExcerpt":"finish the last part together before 5:00","explanation":"Eva writes that they can \"finish the last part together before 5:00\"."},{"questionText":"What should Omar do if he cannot come?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"Call the teacher tomorrow","isCorrect":false},{"text":"Send Eva a message tonight","isCorrect":true},{"text":"Bring his pictures on Wednesday","isCorrect":false},{"text":"Ask another classmate to come","isCorrect":false}],"correctAnswer":"Send Eva a message tonight","evidenceExcerpt":"If you cannot come, send me a message tonight","explanation":"Eva says, \"If you cannot come, send me a message tonight\"."},{"questionText":"How many posters does the teacher want from Eva and Omar?","knowledgePoint":"number-detail","difficulty":"A2","options":[{"text":"One poster","isCorrect":true},{"text":"Two posters","isCorrect":false},{"text":"Three posters","isCorrect":false},{"text":"Four posters","isCorrect":false}],"correctAnswer":"One poster","evidenceExcerpt":"The teacher wants one poster from our pair","explanation":"Eva explains, \"The teacher wants one poster from our pair\"."}]},{"lessonId":"workplace-schedule-change","title":"A routine workplace schedule change","situation":"workplace-schedule-change","readingText":"Hello team, The staff meeting will start at 10:30 on Thursday, thirty minutes later than usual. We will meet in Room 4 because Room 2 is being painted this week. Please bring your weekly notes. I will share the new lunch rota after the meeting. It is a list of each person's lunch time. If you work at the front desk, ask Jo to cover it from 10:20. The meeting should finish by 11:15. Thanks, Nia.","questions":[{"questionText":"Why did Nia write this email?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To ask the team to paint Room 2","isCorrect":false},{"text":"To cancel Thursday's meeting","isCorrect":false},{"text":"To give the team a new lunch rota before the meeting","isCorrect":false},{"text":"To tell the team about a staff-meeting change","isCorrect":true}],"correctAnswer":"To tell the team about a staff-meeting change","evidenceExcerpt":"The staff meeting will start at 10:30 on Thursday, thirty minutes later than usual. We will meet in Room 4 because Room 2 is being painted this week.","explanation":"Nia writes to tell the team about a staff-meeting change: \"The staff meeting will start at 10:30 on Thursday, thirty minutes later than usual. We will meet in Room 4 because Room 2 is being painted this week.\""},{"questionText":"When will the staff meeting start?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"At 10:20 on Thursday","isCorrect":false},{"text":"At 10:30 on Thursday","isCorrect":true},{"text":"At 10:30 on Friday","isCorrect":false},{"text":"At 11:15 on Thursday","isCorrect":false}],"correctAnswer":"At 10:30 on Thursday","evidenceExcerpt":"at 10:30 on Thursday","explanation":"The email states the meeting is \"at 10:30 on Thursday\"."},{"questionText":"How is the new meeting time different from the usual time?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"It is thirty minutes later","isCorrect":true},{"text":"It is thirty minutes earlier","isCorrect":false},{"text":"It is one hour later","isCorrect":false},{"text":"It is one hour earlier","isCorrect":false}],"correctAnswer":"It is thirty minutes later","evidenceExcerpt":"thirty minutes later than usual","explanation":"Nia says the start is \"thirty minutes later than usual\"."},{"questionText":"Which room will the team use?","knowledgePoint":"place-detail","difficulty":"A2","options":[{"text":"Room 2","isCorrect":false},{"text":"Room 3","isCorrect":false},{"text":"The front desk","isCorrect":false},{"text":"Room 4","isCorrect":true}],"correctAnswer":"Room 4","evidenceExcerpt":"We will meet in Room 4","explanation":"Nia writes, \"We will meet in Room 4\"."},{"questionText":"Why will the team meet in Room 4?","knowledgePoint":"reason-detail","difficulty":"A2","options":[{"text":"Room 4 is beside the front desk","isCorrect":false},{"text":"Room 2 is being painted","isCorrect":true},{"text":"The team needs more chairs","isCorrect":false},{"text":"Jo is working in Room 2","isCorrect":false}],"correctAnswer":"Room 2 is being painted","evidenceExcerpt":"because Room 2 is being painted this week","explanation":"Nia gives the reason: \"because Room 2 is being painted this week\"."},{"questionText":"What should team members bring?","knowledgePoint":"requested-item","difficulty":"A2","options":[{"text":"Their weekly notes","isCorrect":true},{"text":"Paint for Room 2","isCorrect":false},{"text":"A new lunch rota","isCorrect":false},{"text":"Keys to Room 4","isCorrect":false}],"correctAnswer":"Their weekly notes","evidenceExcerpt":"Please bring your weekly notes","explanation":"Nia asks everyone to \"Please bring your weekly notes\"."},{"questionText":"What does \"lunch rota\" mean in Nia's email?","knowledgePoint":"vocabulary-in-context","difficulty":"A2","options":[{"text":"A list of each person's lunch time","isCorrect":true},{"text":"A plan for painting Room 2","isCorrect":false},{"text":"A list of the team's weekly notes","isCorrect":false},{"text":"A timetable for the staff meeting","isCorrect":false}],"correctAnswer":"A list of each person's lunch time","evidenceExcerpt":"It is a list of each person's lunch time","explanation":"Nia explains, \"It is a list of each person's lunch time\", so the rota shows when each person has lunch."},{"questionText":"Who should ask Jo to cover the front desk?","knowledgePoint":"requested-person","difficulty":"A2","options":[{"text":"Everyone on the team","isCorrect":false},{"text":"Only Nia","isCorrect":false},{"text":"People who work at the front desk","isCorrect":true},{"text":"People who paint Room 2","isCorrect":false}],"correctAnswer":"People who work at the front desk","evidenceExcerpt":"work at the front desk","explanation":"Nia directs the request to people who \"work at the front desk\"."},{"questionText":"From what time should Jo cover the front desk?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"From 10:20","isCorrect":true},{"text":"From 10:30","isCorrect":false},{"text":"From 11:15","isCorrect":false},{"text":"From 11:30","isCorrect":false}],"correctAnswer":"From 10:20","evidenceExcerpt":"from 10:20","explanation":"The requested cover starts \"from 10:20\"."},{"questionText":"By what time should the meeting finish?","knowledgePoint":"time-detail","difficulty":"A2","options":[{"text":"By 10:30","isCorrect":false},{"text":"By 11:00","isCorrect":false},{"text":"By 11:15","isCorrect":true},{"text":"By 11:30","isCorrect":false}],"correctAnswer":"By 11:15","evidenceExcerpt":"finish by 11:15","explanation":"Nia expects the meeting to \"finish by 11:15\"."}]}]}$learne_a2_reading_payload_23634505253c$::jsonb;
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
    IF EXISTS (SELECT 1 FROM topics WHERE course_id=v_course_id)
       OR EXISTS (SELECT 1 FROM topic_revisions WHERE revision_id=v_revision_id)
       OR EXISTS (
           SELECT 1 FROM topic_revisions tr
           JOIN course_revisions cr ON cr.id=tr.revision_id
           WHERE cr.course_id=v_course_id
       ) THEN
        RAISE EXCEPTION 'Topic 1 must be absent from source rows and all revision snapshots';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 1 THEN
        RAISE EXCEPTION 'Only topic order 1 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,1)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,1)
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
END $a2_reading_topic_one$;
COMMIT;
