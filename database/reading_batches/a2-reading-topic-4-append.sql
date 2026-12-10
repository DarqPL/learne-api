-- Review-only append for Invitations and Social Plans topic 4; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_four$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_topic_one_id BIGINT;
    v_topic_two_id BIGINT;
    v_topic_three_id BIGINT;
    v_topic_one_revision_id BIGINT;
    v_topic_two_revision_id BIGINT;
    v_topic_three_revision_id BIGINT;
    v_source_topic_count INTEGER;
    v_topic_one_count INTEGER;
    v_topic_two_count INTEGER;
    v_topic_three_count INTEGER;
    v_topic_four_count INTEGER;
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
    v_payload JSONB := $learne_a2_reading_topic_four_payload_0a7587458986${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"invitations-and-social-plans","topicName":"Invitations and Social Plans","topicOrder":4,"lessons":[{"lessonId":"birthday-invitation-reply","title":"A Birthday Invitation and Reply","situation":"birthday-invitation-reply","readingText":"Fictional practice email thread — Birthday picnic.\nMia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.\nMia: Please meet me by the blue gate.\nLena: Thanks for the invitation; yes, I can come at 2:30 after art class.\nLena: I will bring a small gift.\nMia: I will bring a cake and paper cups.","questions":[{"questionText":"Who sends the birthday invitation?","knowledgePoint":"participants","difficulty":"A2","options":[{"text":"Lena","isCorrect":false},{"text":"Mia","isCorrect":true},{"text":"Noah","isCorrect":false},{"text":"Jo","isCorrect":false}],"correctAnswer":"Mia","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"Mia sends the invitation. Her message says: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"What event does Mia invite Lena to?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"A birthday picnic","isCorrect":true},{"text":"An art class","isCorrect":false},{"text":"A river walk","isCorrect":false},{"text":"A garden morning","isCorrect":false}],"correctAnswer":"A birthday picnic","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"Mia names the event in her message: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"On what date is the picnic?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"Saturday, 7 June","isCorrect":false},{"text":"Sunday, 14 June","isCorrect":false},{"text":"Saturday, 14 June","isCorrect":true},{"text":"Saturday, 21 June","isCorrect":false}],"correctAnswer":"Saturday, 14 June","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"The invitation gives the date: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"Where will the picnic take place?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At Oak Park","isCorrect":true},{"text":"At the station cafe","isCorrect":false},{"text":"At the river path","isCorrect":false},{"text":"At Maple Square","isCorrect":false}],"correctAnswer":"At Oak Park","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"The invitation says the picnic is at Oak Park: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"What time does the picnic start?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"1:30","isCorrect":false},{"text":"2:00","isCorrect":true},{"text":"2:30","isCorrect":false},{"text":"4:00","isCorrect":false}],"correctAnswer":"2:00","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"The invitation gives the start time: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"When does the picnic finish?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"2:00","isCorrect":false},{"text":"2:30","isCorrect":false},{"text":"3:00","isCorrect":false},{"text":"4:00","isCorrect":true}],"correctAnswer":"4:00","evidenceExcerpt":"Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park.","explanation":"The invitation gives the finish time: Mia: My birthday picnic is on Saturday, 14 June, from 2:00 to 4:00 at Oak Park."},{"questionText":"Where should Lena meet Mia?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"By the blue gate","isCorrect":true},{"text":"Beside the ticket desk","isCorrect":false},{"text":"At the east gate","isCorrect":false},{"text":"By the fountain","isCorrect":false}],"correctAnswer":"By the blue gate","evidenceExcerpt":"Mia: Please meet me by the blue gate.","explanation":"Mia gives the meeting place: Mia: Please meet me by the blue gate."},{"questionText":"Can Lena attend the picnic?","knowledgePoint":"acceptance","difficulty":"A2","options":[{"text":"No, she cannot come","isCorrect":false},{"text":"She has not replied","isCorrect":false},{"text":"Yes, she can come","isCorrect":true},{"text":"She will come on Sunday","isCorrect":false}],"correctAnswer":"Yes, she can come","evidenceExcerpt":"Lena: Thanks for the invitation; yes, I can come at 2:30 after art class.","explanation":"Lena accepts the invitation: Lena: Thanks for the invitation; yes, I can come at 2:30 after art class."},{"questionText":"What time can Lena arrive?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"2:00","isCorrect":false},{"text":"2:30","isCorrect":true},{"text":"3:30","isCorrect":false},{"text":"4:00","isCorrect":false}],"correctAnswer":"2:30","evidenceExcerpt":"Lena: Thanks for the invitation; yes, I can come at 2:30 after art class.","explanation":"Lena says when she can arrive: Lena: Thanks for the invitation; yes, I can come at 2:30 after art class."},{"questionText":"What will Mia bring to the picnic?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"A small gift","isCorrect":false},{"text":"Two apples","isCorrect":false},{"text":"Water and a hat","isCorrect":false},{"text":"A cake and paper cups","isCorrect":true}],"correctAnswer":"A cake and paper cups","evidenceExcerpt":"Mia: I will bring a cake and paper cups.","explanation":"Mia says what she will bring: Mia: I will bring a cake and paper cups."}]},{"lessonId":"weekend-walk-plans","title":"Planning a Weekend Walk","situation":"weekend-walk-plans","readingText":"Fictional practice text-message thread — Weekend walk.\nNoah: I am free on Sunday morning; would you like a walk?\nAmira: Yes, I prefer the river path because it is quiet.\nNoah: We could meet at the east gate at 9:00.\nAmira: The east gate is easy for me; let's meet there at 9:30 instead.\nNoah: Great. I will bring water.\nAmira: I will bring two apples.","questions":[{"questionText":"Who suggests going for a walk?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"Noah","isCorrect":true},{"text":"Amira","isCorrect":false},{"text":"Mia","isCorrect":false},{"text":"Ben","isCorrect":false}],"correctAnswer":"Noah","evidenceExcerpt":"Noah: I am free on Sunday morning; would you like a walk?","explanation":"Noah suggests the walk: Noah: I am free on Sunday morning; would you like a walk?"},{"questionText":"What activity does Noah suggest?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"A birthday picnic","isCorrect":false},{"text":"A walk","isCorrect":true},{"text":"A garden morning","isCorrect":false},{"text":"A film","isCorrect":false}],"correctAnswer":"A walk","evidenceExcerpt":"Noah: I am free on Sunday morning; would you like a walk?","explanation":"Noah asks Amira to go for a walk: Noah: I am free on Sunday morning; would you like a walk?"},{"questionText":"When is Noah free?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"Saturday afternoon","isCorrect":false},{"text":"Sunday morning","isCorrect":true},{"text":"Sunday evening","isCorrect":false},{"text":"Monday morning","isCorrect":false}],"correctAnswer":"Sunday morning","evidenceExcerpt":"Noah: I am free on Sunday morning; would you like a walk?","explanation":"Noah says when he is free: Noah: I am free on Sunday morning; would you like a walk?"},{"questionText":"Which path does Amira prefer?","knowledgePoint":"participants","difficulty":"A2","options":[{"text":"The river path","isCorrect":true},{"text":"The garden path","isCorrect":false},{"text":"The park road","isCorrect":false},{"text":"The lake road","isCorrect":false}],"correctAnswer":"The river path","evidenceExcerpt":"Amira: Yes, I prefer the river path because it is quiet.","explanation":"Amira names her preferred path: Amira: Yes, I prefer the river path because it is quiet."},{"questionText":"Why does Amira prefer the river path?","knowledgePoint":"stated-reason","difficulty":"A2","options":[{"text":"It is quiet","isCorrect":true},{"text":"It is near her home","isCorrect":false},{"text":"It has a cafe","isCorrect":false},{"text":"It is very short","isCorrect":false}],"correctAnswer":"It is quiet","evidenceExcerpt":"Amira: Yes, I prefer the river path because it is quiet.","explanation":"Amira gives her reason: Amira: Yes, I prefer the river path because it is quiet."},{"questionText":"What time does Noah first suggest?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"8:30","isCorrect":false},{"text":"9:00","isCorrect":true},{"text":"9:30","isCorrect":false},{"text":"10:00","isCorrect":false}],"correctAnswer":"9:00","evidenceExcerpt":"Noah: We could meet at the east gate at 9:00.","explanation":"Noah's first suggested time is 9:00: Noah: We could meet at the east gate at 9:00."},{"questionText":"What time do they finally agree to meet?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"8:30","isCorrect":false},{"text":"9:00","isCorrect":false},{"text":"9:30","isCorrect":true},{"text":"10:00","isCorrect":false}],"correctAnswer":"9:30","evidenceExcerpt":"Amira: The east gate is easy for me; let's meet there at 9:30 instead.","explanation":"Amira changes the time and Noah agrees: Amira: The east gate is easy for me; let's meet there at 9:30 instead."},{"questionText":"Where do they agree to meet?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At the blue gate","isCorrect":false},{"text":"At Oak Park","isCorrect":false},{"text":"At the station cafe","isCorrect":false},{"text":"At the east gate","isCorrect":true}],"correctAnswer":"At the east gate","evidenceExcerpt":"Amira: The east gate is easy for me; let's meet there at 9:30 instead.","explanation":"Amira confirms the meeting place: Amira: The east gate is easy for me; let's meet there at 9:30 instead."},{"questionText":"What will Noah bring?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"A cake","isCorrect":false},{"text":"Water","isCorrect":true},{"text":"Paper cups","isCorrect":false},{"text":"A small gift","isCorrect":false}],"correctAnswer":"Water","evidenceExcerpt":"Noah: Great. I will bring water.","explanation":"Noah says he will bring water: Noah: Great. I will bring water."},{"questionText":"What will Amira bring?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"Two apples","isCorrect":true},{"text":"A cake","isCorrect":false},{"text":"A bottle of juice","isCorrect":false},{"text":"A hat","isCorrect":false}],"correctAnswer":"Two apples","evidenceExcerpt":"Amira: I will bring two apples.","explanation":"Amira says what she will bring: Amira: I will bring two apples."}]},{"lessonId":"neighbourhood-event-message","title":"A Neighbourhood Event Message","situation":"neighbourhood-event-message","readingText":"Fictional practice group message — Maple Square Garden Morning.\nFrom: Jo, Cedar Street group\nJo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.\nJo: Children and adults may join.\nJo: Please bring a hat and a bottle of water.\nKai: I will come with my brother.\nKai: We can meet the group beside the fountain at 9:00.\nJo: The event is free; we will plant flowers in the garden beds.","questions":[{"questionText":"Who sends the group invitation?","knowledgePoint":"participants","difficulty":"A2","options":[{"text":"Kai","isCorrect":false},{"text":"Noah","isCorrect":false},{"text":"Jo","isCorrect":true},{"text":"Ben","isCorrect":false}],"correctAnswer":"Jo","evidenceExcerpt":"Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.","explanation":"Jo sends the invitation: Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square."},{"questionText":"Who may join the garden morning?","knowledgePoint":"audience","difficulty":"A2","options":[{"text":"Only children","isCorrect":false},{"text":"Only Cedar Street group leaders","isCorrect":false},{"text":"Only adults","isCorrect":false},{"text":"Children and adults","isCorrect":true}],"correctAnswer":"Children and adults","evidenceExcerpt":"Jo: Children and adults may join.","explanation":"Jo states who may join: Jo: Children and adults may join."},{"questionText":"On what date is the garden morning?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"Sunday, 15 June","isCorrect":false},{"text":"Saturday, 22 June","isCorrect":false},{"text":"Sunday, 22 June","isCorrect":true},{"text":"Sunday, 29 June","isCorrect":false}],"correctAnswer":"Sunday, 22 June","evidenceExcerpt":"Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.","explanation":"Jo gives the date in the invitation: Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square."},{"questionText":"Where will the garden morning take place?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At Maple Square","isCorrect":true},{"text":"At Oak Park","isCorrect":false},{"text":"At the east gate","isCorrect":false},{"text":"At the station cafe","isCorrect":false}],"correctAnswer":"At Maple Square","evidenceExcerpt":"Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.","explanation":"Jo names Maple Square as the place: Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square."},{"questionText":"What time does the event start?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"8:30","isCorrect":false},{"text":"9:00","isCorrect":true},{"text":"9:30","isCorrect":false},{"text":"11:00","isCorrect":false}],"correctAnswer":"9:00","evidenceExcerpt":"Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.","explanation":"The invitation gives the start time: Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square."},{"questionText":"What time does the event finish?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"9:00","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"10:30","isCorrect":false},{"text":"11:00","isCorrect":true}],"correctAnswer":"11:00","evidenceExcerpt":"Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square.","explanation":"The invitation gives the finish time: Jo: Join our garden morning on Sunday, 22 June, from 9:00 to 11:00 at Maple Square."},{"questionText":"What should people bring?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"A hat and a bottle of water","isCorrect":true},{"text":"A cake and paper cups","isCorrect":false},{"text":"Two apples","isCorrect":false},{"text":"Film tickets","isCorrect":false}],"correctAnswer":"A hat and a bottle of water","evidenceExcerpt":"Jo: Please bring a hat and a bottle of water.","explanation":"Jo lists what people should bring: Jo: Please bring a hat and a bottle of water."},{"questionText":"Who will Kai bring with him?","knowledgePoint":"participants","difficulty":"A2","options":[{"text":"His cousin","isCorrect":false},{"text":"His brother","isCorrect":true},{"text":"His teacher","isCorrect":false},{"text":"His neighbour","isCorrect":false}],"correctAnswer":"His brother","evidenceExcerpt":"Kai: I will come with my brother.","explanation":"Kai says who will come with him: Kai: I will come with my brother."},{"questionText":"Where will Kai meet the group?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"By the blue gate","isCorrect":false},{"text":"At the east gate","isCorrect":false},{"text":"Beside the fountain","isCorrect":true},{"text":"At the ticket desk","isCorrect":false}],"correctAnswer":"Beside the fountain","evidenceExcerpt":"Kai: We can meet the group beside the fountain at 9:00.","explanation":"Kai gives the meeting place: Kai: We can meet the group beside the fountain at 9:00."},{"questionText":"What will people do at the event?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"Watch a film","isCorrect":false},{"text":"Walk beside the river","isCorrect":false},{"text":"Have a birthday picnic","isCorrect":false},{"text":"Plant flowers","isCorrect":true}],"correctAnswer":"Plant flowers","evidenceExcerpt":"Jo: The event is free; we will plant flowers in the garden beds.","explanation":"Jo says what the group will do: Jo: The event is free; we will plant flowers in the garden beds."}]},{"lessonId":"changing-social-plans","title":"Changing Social Plans","situation":"changing-social-plans","readingText":"Fictional practice message thread — Changed plans.\nElla: I planned to meet Ben at the park cafe at 3:00 on Saturday.\nElla: I cannot reach the park cafe by 3:00 because my bus is delayed.\nElla: Could we meet at the station cafe at 3:30 instead?\nBen: Yes, I will wait beside the ticket desk.\nElla: My bus will arrive at 3:20. I will message Ben when I get there.\nBen: Okay, I will bring the film tickets.","questions":[{"questionText":"Where did Ella first plan to meet Ben?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"At the park cafe","isCorrect":true},{"text":"At the station cafe","isCorrect":false},{"text":"At Oak Park","isCorrect":false},{"text":"At Maple Square","isCorrect":false}],"correctAnswer":"At the park cafe","evidenceExcerpt":"Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday.","explanation":"Ella states the first meeting place: Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday."},{"questionText":"What time was the first meeting?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"2:30","isCorrect":false},{"text":"3:00","isCorrect":true},{"text":"3:20","isCorrect":false},{"text":"3:30","isCorrect":false}],"correctAnswer":"3:00","evidenceExcerpt":"Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday.","explanation":"Ella states the first meeting time: Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday."},{"questionText":"On what day was the first meeting planned?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"Friday","isCorrect":false},{"text":"Sunday","isCorrect":false},{"text":"Saturday","isCorrect":true},{"text":"Monday","isCorrect":false}],"correctAnswer":"Saturday","evidenceExcerpt":"Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday.","explanation":"Ella says the plan was for Saturday: Ella: I planned to meet Ben at the park cafe at 3:00 on Saturday."},{"questionText":"Why can Ella not reach the park cafe by 3:00?","knowledgePoint":"stated-reason","difficulty":"A2","options":[{"text":"Her bus is delayed","isCorrect":true},{"text":"The cafe is closed","isCorrect":false},{"text":"Ben is late","isCorrect":false},{"text":"She has an art class","isCorrect":false}],"correctAnswer":"Her bus is delayed","evidenceExcerpt":"Ella: I cannot reach the park cafe by 3:00 because my bus is delayed.","explanation":"Ella gives the reason: Ella: I cannot reach the park cafe by 3:00 because my bus is delayed."},{"questionText":"Where does Ella suggest meeting instead?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"At the park cafe","isCorrect":false},{"text":"At the river path","isCorrect":false},{"text":"At the station cafe","isCorrect":true},{"text":"At the east gate","isCorrect":false}],"correctAnswer":"At the station cafe","evidenceExcerpt":"Ella: Could we meet at the station cafe at 3:30 instead?","explanation":"Ella suggests a new place: Ella: Could we meet at the station cafe at 3:30 instead?"},{"questionText":"What time does Ella suggest for the new meeting?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"3:00","isCorrect":false},{"text":"3:20","isCorrect":false},{"text":"3:30","isCorrect":true},{"text":"4:00","isCorrect":false}],"correctAnswer":"3:30","evidenceExcerpt":"Ella: Could we meet at the station cafe at 3:30 instead?","explanation":"Ella suggests the new time: Ella: Could we meet at the station cafe at 3:30 instead?"},{"questionText":"Where will Ben wait?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"By the blue gate","isCorrect":false},{"text":"Beside the ticket desk","isCorrect":true},{"text":"Beside the fountain","isCorrect":false},{"text":"At the park entrance","isCorrect":false}],"correctAnswer":"Beside the ticket desk","evidenceExcerpt":"Ben: Yes, I will wait beside the ticket desk.","explanation":"Ben says where he will wait: Ben: Yes, I will wait beside the ticket desk."},{"questionText":"What time will Ella's bus arrive?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"3:00","isCorrect":false},{"text":"3:10","isCorrect":false},{"text":"3:20","isCorrect":true},{"text":"3:30","isCorrect":false}],"correctAnswer":"3:20","evidenceExcerpt":"Ella: My bus will arrive at 3:20. I will message Ben when I get there.","explanation":"Ella gives the bus arrival time: Ella: My bus will arrive at 3:20. I will message Ben when I get there."},{"questionText":"What will Ella do when she gets there?","knowledgePoint":"next-step","difficulty":"A2","options":[{"text":"Call the cafe","isCorrect":false},{"text":"Bring a cake","isCorrect":false},{"text":"Wait by the blue gate","isCorrect":false},{"text":"Message Ben","isCorrect":true}],"correctAnswer":"Message Ben","evidenceExcerpt":"Ella: My bus will arrive at 3:20. I will message Ben when I get there.","explanation":"Ella says what she will do: Ella: My bus will arrive at 3:20. I will message Ben when I get there."},{"questionText":"What will Ben bring?","knowledgePoint":"practical-details","difficulty":"A2","options":[{"text":"Two apples","isCorrect":false},{"text":"A small gift","isCorrect":false},{"text":"The film tickets","isCorrect":true},{"text":"A bottle of water","isCorrect":false}],"correctAnswer":"The film tickets","evidenceExcerpt":"Ben: Okay, I will bring the film tickets.","explanation":"Ben says what he will bring: Ben: Okay, I will bring the film tickets."}]}]}$learne_a2_reading_topic_four_payload_0a7587458986$::jsonb;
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
    IF v_source_topic_count <> 3 THEN
        RAISE EXCEPTION 'Topics 1 to 3 must be the only existing source topics';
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

    SELECT count(*) INTO v_topic_three_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Timetables and Schedules'
      AND t.order_index=3;
    IF v_topic_three_count <> 1 THEN
        RAISE EXCEPTION 'Topic 3 source identity mismatch';
    END IF;
    SELECT t.id INTO v_topic_three_id
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Timetables and Schedules'
      AND t.order_index=3
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 3 source changed during preflight';
    END IF;

    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 3 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 3 before append';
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
    SELECT tr.id INTO v_topic_three_revision_id
    FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id AND tr.source_topic_id=v_topic_three_id
      AND tr.name='Timetables and Schedules' AND tr.order_index=3
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 3 revision snapshot does not match its source';
    END IF;

    SELECT count(*) INTO v_topic_four_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.order_index=4;
    IF v_topic_four_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=4
    ) THEN
        RAISE EXCEPTION 'Topic four must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 5 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 5 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 4 THEN
        RAISE EXCEPTION 'Only topic order 4 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,4)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,4)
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
END $a2_reading_topic_four$;
COMMIT;
