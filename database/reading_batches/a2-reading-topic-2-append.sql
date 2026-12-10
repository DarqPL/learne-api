-- Review-only append for Signs and Public Notices topic 2; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_two$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_topic_one_id BIGINT;
    v_topic_one_revision_id BIGINT;
    v_topic_one_count INTEGER;
    v_topic_one_revision_count INTEGER;
    v_topic_two_count INTEGER;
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
    v_payload JSONB := $learne_a2_reading_topic_two_payload_6c1fe5b2a9cb${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"signs-and-public-notices","topicName":"Signs and Public Notices","topicOrder":2,"lessons":[{"lessonId":"library-rules-opening-times","title":"Library Rules and Opening Times","situation":"library-rules-opening-times","readingText":"RIVERBANK LIBRARY. Opening hours are Monday to Friday, 9:00 to 18:00; Saturday, 10:00 to 14:00. Closed Sunday. Please return books in the box beside the front door when the library is closed. Children under 12 must stay with an adult. Use quiet voices in the reading room. Study rooms are free; ask at the desk to book one.","questions":[{"questionText":"Why is the Riverbank Library notice displayed?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To tell visitors the library's opening hours","isCorrect":true},{"text":"To invite visitors to a book sale","isCorrect":false},{"text":"To explain how to join a reading club","isCorrect":false},{"text":"To advertise a new study room","isCorrect":false}],"correctAnswer":"To tell visitors the library's opening hours","evidenceExcerpt":"Opening hours are Monday to Friday, 9:00 to 18:00; Saturday, 10:00 to 14:00.","explanation":"The notice says, \"Opening hours are Monday to Friday, 9:00 to 18:00; Saturday, 10:00 to 14:00.\", so it is meant to tell visitors the library's opening hours."},{"questionText":"What time does Riverbank Library open from Monday to Friday?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At 10:00","isCorrect":false},{"text":"At 9:00","isCorrect":true},{"text":"At 14:00","isCorrect":false},{"text":"At 18:00","isCorrect":false}],"correctAnswer":"At 9:00","evidenceExcerpt":"Monday to Friday, 9:00 to 18:00","explanation":"The notice says, \"Monday to Friday, 9:00 to 18:00\", so it opens at 9:00."},{"questionText":"When may visitors use the return box?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"Before the library opens","isCorrect":false},{"text":"On Saturday only","isCorrect":false},{"text":"When the library is closed","isCorrect":true},{"text":"During the reading club","isCorrect":false}],"correctAnswer":"When the library is closed","evidenceExcerpt":"when the library is closed","explanation":"The notice says, \"when the library is closed\", so visitors may use the return box when the library is closed."},{"questionText":"What must children under 12 do in the library?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"Use the reading room alone","isCorrect":false},{"text":"Return books before 14:00","isCorrect":false},{"text":"Ask for a study room","isCorrect":false},{"text":"Stay with an adult","isCorrect":true}],"correctAnswer":"Stay with an adult","evidenceExcerpt":"Children under 12 must stay with an adult","explanation":"The rule says, \"Children under 12 must stay with an adult\", so children must stay with an adult."},{"questionText":"How should visitors speak in the reading room?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"They should speak to the desk worker","isCorrect":false},{"text":"They should use quiet voices","isCorrect":true},{"text":"They should read aloud","isCorrect":false},{"text":"They should speak outside only","isCorrect":false}],"correctAnswer":"They should use quiet voices","evidenceExcerpt":"Use quiet voices in the reading room","explanation":"The notice asks visitors to \"Use quiet voices in the reading room\", so visitors should use quiet voices."},{"questionText":"What should a visitor do to book a study room?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"Ask at the desk","isCorrect":true},{"text":"Return a book first","isCorrect":false},{"text":"Come on Sunday","isCorrect":false},{"text":"Bring an adult","isCorrect":false}],"correctAnswer":"Ask at the desk","evidenceExcerpt":"ask at the desk to book one","explanation":"The notice says, \"ask at the desk to book one\", so visitors should ask at the desk."},{"questionText":"On which day is Riverbank Library closed?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"Monday","isCorrect":false},{"text":"Saturday","isCorrect":false},{"text":"Friday","isCorrect":false},{"text":"Sunday","isCorrect":true}],"correctAnswer":"Sunday","evidenceExcerpt":"Closed Sunday","explanation":"The notice says, \"Closed Sunday\", so the library is closed on Sunday."},{"questionText":"What does \"book one\" mean in the notice?","knowledgePoint":"vocabulary-in-context","difficulty":"A2","options":[{"text":"Read a book in the room","isCorrect":false},{"text":"Borrow a book from the desk","isCorrect":false},{"text":"Reserve a study room","isCorrect":true},{"text":"Buy a book at the library","isCorrect":false}],"correctAnswer":"Reserve a study room","evidenceExcerpt":"Study rooms are free; ask at the desk to book one","explanation":"The notice says, \"Study rooms are free; ask at the desk to book one\". Here, \"book one\" means reserve a study room."},{"questionText":"How much does it cost to use a study room?","knowledgePoint":"cost-detail","difficulty":"A2","options":[{"text":"It is free","isCorrect":true},{"text":"It costs money","isCorrect":false},{"text":"Visitors must bring a book","isCorrect":false},{"text":"The notice does not say","isCorrect":false}],"correctAnswer":"It is free","evidenceExcerpt":"Study rooms are free","explanation":"The notice says, \"Study rooms are free\", so it is free."},{"questionText":"Where is the book-return box?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"In the reading room","isCorrect":false},{"text":"Beside the front door","isCorrect":true},{"text":"At the study-room desk","isCorrect":false},{"text":"Outside the library garden","isCorrect":false}],"correctAnswer":"Beside the front door","evidenceExcerpt":"the box beside the front door","explanation":"The notice says, \"the box beside the front door\", so the return box is beside the front door."}]},{"lessonId":"community-centre-noticeboard","title":"Community Centre Noticeboard","situation":"community-centre-noticeboard","readingText":"COMMUNITY CENTRE NOTICEBOARD. Family Art Morning is on Saturday, 12 April, from 10:00 to 12:00 in Room 2. Children aged 7 to 12 can make a paper picture with an adult. Please bring coloured pencils; paper is provided. The activity is free, but spaces are limited. Write your name at the front desk by Thursday to join. The cafe will be open for drinks after the activity.","questions":[{"questionText":"Why is the Family Art Morning notice posted?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To ask people to clean Room 2","isCorrect":false},{"text":"To advertise a cafe job","isCorrect":false},{"text":"To give families details about Family Art Morning","isCorrect":true},{"text":"To announce that the centre is closed","isCorrect":false}],"correctAnswer":"To give families details about Family Art Morning","evidenceExcerpt":"Family Art Morning is on Saturday, 12 April, from 10:00 to 12:00 in Room 2.","explanation":"The notice says, \"Family Art Morning is on Saturday, 12 April, from 10:00 to 12:00 in Room 2.\", so its purpose is to give families details about Family Art Morning."},{"questionText":"When is Family Art Morning?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"On Thursday, 12 April","isCorrect":false},{"text":"On Saturday, 12 April","isCorrect":false},{"text":"On Saturday, 12 April, from 10:00 to 12:00","isCorrect":true},{"text":"On Sunday, from 10:00 to 12:00","isCorrect":false}],"correctAnswer":"On Saturday, 12 April, from 10:00 to 12:00","evidenceExcerpt":"Saturday, 12 April, from 10:00 to 12:00","explanation":"The notice says, \"Saturday, 12 April, from 10:00 to 12:00\", so Family Art Morning is on Saturday, 12 April, from 10:00 to 12:00."},{"questionText":"Where will the art activity take place?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At the front desk","isCorrect":false},{"text":"In the cafe","isCorrect":false},{"text":"In the reading room","isCorrect":false},{"text":"In Room 2","isCorrect":true}],"correctAnswer":"In Room 2","evidenceExcerpt":"in Room 2","explanation":"The notice says the activity is \"in Room 2\", so the activity will take place in Room 2."},{"questionText":"Who can make a paper picture?","knowledgePoint":"audience","difficulty":"A2","options":[{"text":"Children aged 7 to 12 with an adult","isCorrect":true},{"text":"Only children under 7","isCorrect":false},{"text":"Adults who bring paper","isCorrect":false},{"text":"Cafe workers after 12:00","isCorrect":false}],"correctAnswer":"Children aged 7 to 12 with an adult","evidenceExcerpt":"Children aged 7 to 12 can make a paper picture with an adult","explanation":"The notice says, \"Children aged 7 to 12 can make a paper picture with an adult\", so children aged 7 to 12 with an adult can make a picture."},{"questionText":"What should families bring?","knowledgePoint":"requested-item","difficulty":"A2","options":[{"text":"Paper","isCorrect":false},{"text":"Drinks from the cafe","isCorrect":false},{"text":"Coloured pencils","isCorrect":true},{"text":"A picture made at home","isCorrect":false}],"correctAnswer":"Coloured pencils","evidenceExcerpt":"Please bring coloured pencils","explanation":"The notice says, \"Please bring coloured pencils\", so families should bring coloured pencils."},{"questionText":"What will the centre provide for the activity?","knowledgePoint":"materials-detail","difficulty":"A2","options":[{"text":"Coloured pencils","isCorrect":false},{"text":"Paper","isCorrect":true},{"text":"A paper picture","isCorrect":false},{"text":"A drink","isCorrect":false}],"correctAnswer":"Paper","evidenceExcerpt":"paper is provided","explanation":"The notice says, \"paper is provided\", so the centre will provide paper."},{"questionText":"How much does it cost to join the activity?","knowledgePoint":"cost-detail","difficulty":"A2","options":[{"text":"It is free","isCorrect":true},{"text":"It costs 12 dollars","isCorrect":false},{"text":"Adults pay at the desk","isCorrect":false},{"text":"Families must buy drinks","isCorrect":false}],"correctAnswer":"It is free","evidenceExcerpt":"The activity is free","explanation":"The notice says, \"The activity is free\", so it is free to join."},{"questionText":"What must someone do by Thursday to join?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"Bring a paper picture","isCorrect":false},{"text":"Pay at the front desk","isCorrect":false},{"text":"Write their name at the front desk","isCorrect":true},{"text":"Buy coloured pencils at the cafe","isCorrect":false}],"correctAnswer":"Write their name at the front desk","evidenceExcerpt":"Write your name at the front desk by Thursday to join","explanation":"The notice says, \"Write your name at the front desk by Thursday to join\", so people should write their name at the front desk."},{"questionText":"When can visitors get drinks at the cafe?","knowledgePoint":"sequence","difficulty":"A2","options":[{"text":"Before the centre opens","isCorrect":false},{"text":"During the art activity","isCorrect":false},{"text":"Only on Thursday","isCorrect":false},{"text":"After the activity","isCorrect":true}],"correctAnswer":"After the activity","evidenceExcerpt":"The cafe will be open for drinks after the activity","explanation":"The notice says, \"The cafe will be open for drinks after the activity\", so visitors can get drinks after the activity."},{"questionText":"What does \"spaces are limited\" mean?","knowledgePoint":"vocabulary-in-context","difficulty":"A2","options":[{"text":"Only a small number of people can join","isCorrect":true},{"text":"People can join only for a short time","isCorrect":false},{"text":"The activity will last a short time","isCorrect":false},{"text":"The room has no chairs","isCorrect":false}],"correctAnswer":"Only a small number of people can join","evidenceExcerpt":"The activity is free, but spaces are limited","explanation":"The notice says, \"The activity is free, but spaces are limited\". The phrase \"spaces are limited\" means only a small number of people can join."}]},{"lessonId":"public-transport-notices","title":"Public Transport Notices","situation":"public-transport-notices","readingText":"TOWN LINK BUS NOTICE. On Saturday, Bus 4 will not stop at Market Street because road work is planned there. Please use Oak Square stop instead. Bus 4 will leave Oak Square at 9:20 and 9:50. The trip to Lake Road takes about 15 minutes. This notice is for Town Link Bus 4 only. Other buses use their usual stops. Ask the driver if you need help with your ticket.","questions":[{"questionText":"Why is the Town Link bus notice posted?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To sell tickets for a bus trip","isCorrect":false},{"text":"To explain how to drive Bus 4","isCorrect":false},{"text":"To tell passengers about a stop change and bus times","isCorrect":true},{"text":"To announce that all buses are closed","isCorrect":false}],"correctAnswer":"To tell passengers about a stop change and bus times","evidenceExcerpt":"On Saturday, Bus 4 will not stop at Market Street because road work is planned there. Please use Oak Square stop instead. Bus 4 will leave Oak Square at 9:20 and 9:50.","explanation":"The notice says, \"On Saturday, Bus 4 will not stop at Market Street because road work is planned there. Please use Oak Square stop instead. Bus 4 will leave Oak Square at 9:20 and 9:50.\", so its purpose is to tell passengers about a stop change and bus times."},{"questionText":"Why will Bus 4 not stop at Market Street on Saturday?","knowledgePoint":"reason-detail","difficulty":"A2","options":[{"text":"Oak Square is being repaired","isCorrect":false},{"text":"The trip takes 15 minutes","isCorrect":false},{"text":"Oak Square is closed","isCorrect":false},{"text":"Road work is planned there","isCorrect":true}],"correctAnswer":"Road work is planned there","evidenceExcerpt":"because road work is planned there","explanation":"The notice says, \"because road work is planned there\", so road work is planned there."},{"questionText":"Which stop should passengers use instead of Market Street?","knowledgePoint":"schedule-change","difficulty":"A2","options":[{"text":"Market Street stop","isCorrect":false},{"text":"Oak Square stop","isCorrect":true},{"text":"Lake Road stop","isCorrect":false},{"text":"The bus terminal","isCorrect":false}],"correctAnswer":"Oak Square stop","evidenceExcerpt":"Please use Oak Square stop instead","explanation":"The notice says, \"Please use Oak Square stop instead\", so passengers should use Oak Square stop."},{"questionText":"At what times will Bus 4 leave Oak Square?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At 9:20 and 9:50","isCorrect":true},{"text":"At 9:20 and 10:50","isCorrect":false},{"text":"At 9:00 and 9:30","isCorrect":false},{"text":"At 9:50 and 10:20","isCorrect":false}],"correctAnswer":"At 9:20 and 9:50","evidenceExcerpt":"Bus 4 will leave Oak Square at 9:20 and 9:50","explanation":"The notice says, \"Bus 4 will leave Oak Square at 9:20 and 9:50\", so it will leave at 9:20 and 9:50."},{"questionText":"How long does the trip to Lake Road take?","knowledgePoint":"duration-detail","difficulty":"A2","options":[{"text":"About 50 minutes","isCorrect":false},{"text":"About 20 minutes","isCorrect":false},{"text":"About 9 minutes","isCorrect":false},{"text":"About 15 minutes","isCorrect":true}],"correctAnswer":"About 15 minutes","evidenceExcerpt":"The trip to Lake Road takes about 15 minutes","explanation":"The notice says, \"The trip to Lake Road takes about 15 minutes\", so the trip takes about 15 minutes."},{"questionText":"Which service does this notice describe?","knowledgePoint":"audience","difficulty":"A2","options":[{"text":"All buses in town","isCorrect":false},{"text":"The Lake Road service","isCorrect":false},{"text":"Town Link Bus 4 only","isCorrect":true},{"text":"The Oak Square train","isCorrect":false}],"correctAnswer":"Town Link Bus 4 only","evidenceExcerpt":"This notice is for Town Link Bus 4 only","explanation":"The notice says, \"This notice is for Town Link Bus 4 only\", so it describes Town Link Bus 4 only."},{"questionText":"What will other buses do?","knowledgePoint":"explicit-detail","difficulty":"A2","options":[{"text":"Use their usual stops","isCorrect":true},{"text":"Stop at Oak Square only","isCorrect":false},{"text":"Leave at 9:20 and 9:50","isCorrect":false},{"text":"Go to Market Street","isCorrect":false}],"correctAnswer":"Use their usual stops","evidenceExcerpt":"Other buses use their usual stops","explanation":"The notice says, \"Other buses use their usual stops\", so other buses use their usual stops."},{"questionText":"Who can help a passenger with a ticket?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"The driver","isCorrect":true},{"text":"The centre worker","isCorrect":false},{"text":"A passenger at Market Street","isCorrect":false},{"text":"A ticket seller","isCorrect":false}],"correctAnswer":"The driver","evidenceExcerpt":"Ask the driver if you need help with your ticket","explanation":"The notice says, \"Ask the driver if you need help with your ticket\", so the driver can help a passenger with a ticket."},{"questionText":"What should passengers do instead of waiting at Market Street?","knowledgePoint":"simple-inference","difficulty":"A2","options":[{"text":"Use Oak Square stop instead","isCorrect":true},{"text":"Wait until Sunday","isCorrect":false},{"text":"Take another bus from Lake Road","isCorrect":false},{"text":"Ask for a new ticket","isCorrect":false}],"correctAnswer":"Use Oak Square stop instead","evidenceExcerpt":"Please use Oak Square stop instead","explanation":"Since Bus 4 will not stop at Market Street, the notice says, \"Please use Oak Square stop instead\", so passengers should use Oak Square stop instead."},{"questionText":"On which day will Bus 4 miss Market Street?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"On Friday","isCorrect":false},{"text":"On Sunday","isCorrect":false},{"text":"On Saturday","isCorrect":true},{"text":"On Monday","isCorrect":false}],"correctAnswer":"On Saturday","evidenceExcerpt":"On Saturday, Bus 4 will not stop at Market Street","explanation":"The notice says, \"On Saturday, Bus 4 will not stop at Market Street\", so Bus 4 will miss Market Street on Saturday."}]},{"lessonId":"park-public-facility-signs","title":"Park and Public Facility Signs","situation":"park-public-facility-signs","readingText":"MEADOW PARK VISITOR SIGN: Gates open daily from 7:00 to 19:00. Visitors may use picnic tables and the outdoor reading area. Keep dogs on a lead near the flower garden. A lead is a strap held while walking a dog. Ball games are allowed on the wide grass field, not beside the pond. Put rubbish in the green bins. The water fountain fills bottles; cups are not provided. The garden closes at 17:00 each day.","questions":[{"questionText":"Why is the Meadow Park sign displayed?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"To invite visitors to plant flowers","isCorrect":false},{"text":"To tell visitors the pond is closed","isCorrect":false},{"text":"To advertise a park cafe","isCorrect":false},{"text":"To explain park times and visitor rules","isCorrect":true}],"correctAnswer":"To explain park times and visitor rules","evidenceExcerpt":"Gates open daily from 7:00 to 19:00. Visitors may use picnic tables and the outdoor reading area. Keep dogs on a lead near the flower garden.","explanation":"The sign says, \"Gates open daily from 7:00 to 19:00. Visitors may use picnic tables and the outdoor reading area. Keep dogs on a lead near the flower garden.\", so its purpose is to explain park times and visitor rules."},{"questionText":"What time do the park gates open?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At 7:00","isCorrect":true},{"text":"At 17:00","isCorrect":false},{"text":"At 19:00","isCorrect":false},{"text":"At 10:00","isCorrect":false}],"correctAnswer":"At 7:00","evidenceExcerpt":"Gates open daily from 7:00 to 19:00","explanation":"The sign says, \"Gates open daily from 7:00 to 19:00\", so the park gates open at 7:00."},{"questionText":"What time do the park gates close?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At 7:00","isCorrect":false},{"text":"At 17:00","isCorrect":false},{"text":"At 19:00","isCorrect":true},{"text":"At 12:00","isCorrect":false}],"correctAnswer":"At 19:00","evidenceExcerpt":"Gates open daily from 7:00 to 19:00","explanation":"The sign says, \"Gates open daily from 7:00 to 19:00\", so the park gates close at 19:00."},{"questionText":"Which two places does the sign explicitly say visitors may use?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"The flower garden and pond","isCorrect":false},{"text":"Picnic tables and the outdoor reading area","isCorrect":true},{"text":"The cafe and indoor reading room","isCorrect":false},{"text":"The ball field and the water fountain only","isCorrect":false}],"correctAnswer":"Picnic tables and the outdoor reading area","evidenceExcerpt":"Visitors may use picnic tables and the outdoor reading area","explanation":"The sign says, \"Visitors may use picnic tables and the outdoor reading area\", so visitors may use picnic tables and the outdoor reading area."},{"questionText":"What should visitors do with dogs near the flower garden?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"Let them run on the wide grass field","isCorrect":false},{"text":"Keep dogs on a lead","isCorrect":true},{"text":"Leave them by the pond","isCorrect":false},{"text":"Carry them near the flowers","isCorrect":false}],"correctAnswer":"Keep dogs on a lead","evidenceExcerpt":"Keep dogs on a lead near the flower garden","explanation":"The sign says, \"Keep dogs on a lead near the flower garden\", so visitors should keep dogs on a lead."},{"questionText":"What does \"lead\" mean on this sign?","knowledgePoint":"vocabulary-in-context","difficulty":"A2","options":[{"text":"A path beside the garden","isCorrect":false},{"text":"A strap held while walking a dog","isCorrect":true},{"text":"A place for dogs to sleep","isCorrect":false},{"text":"A sign at the park gate","isCorrect":false}],"correctAnswer":"A strap held while walking a dog","evidenceExcerpt":"A lead is a strap held while walking a dog","explanation":"The sign says, \"A lead is a strap held while walking a dog\", so a lead means a strap held while walking a dog."},{"questionText":"Where are ball games allowed?","knowledgePoint":"rule-permission","difficulty":"A2","options":[{"text":"Beside the pond","isCorrect":false},{"text":"In the flower garden","isCorrect":false},{"text":"On the wide grass field","isCorrect":true},{"text":"In the reading area","isCorrect":false}],"correctAnswer":"On the wide grass field","evidenceExcerpt":"Ball games are allowed on the wide grass field","explanation":"The sign says, \"Ball games are allowed on the wide grass field\", so ball games are allowed on the wide grass field."},{"questionText":"Where should visitors put rubbish?","knowledgePoint":"requested-action","difficulty":"A2","options":[{"text":"In the green bins","isCorrect":true},{"text":"Beside the pond","isCorrect":false},{"text":"In the flower garden","isCorrect":false},{"text":"At the park gate","isCorrect":false}],"correctAnswer":"In the green bins","evidenceExcerpt":"Put rubbish in the green bins","explanation":"The sign says, \"Put rubbish in the green bins\", so visitors should put rubbish in the green bins."},{"questionText":"What is the water fountain for?","knowledgePoint":"purpose","difficulty":"A2","options":[{"text":"Washing picnic tables","isCorrect":false},{"text":"Cooling food","isCorrect":false},{"text":"Cleaning dogs","isCorrect":false},{"text":"Filling bottles","isCorrect":true}],"correctAnswer":"Filling bottles","evidenceExcerpt":"The water fountain fills bottles","explanation":"The sign says, \"The water fountain fills bottles\", so the water fountain is for filling bottles."},{"questionText":"What time does the flower garden close?","knowledgePoint":"time-place","difficulty":"A2","options":[{"text":"At 19:00","isCorrect":false},{"text":"At 17:00","isCorrect":true},{"text":"At 7:00","isCorrect":false},{"text":"At 14:00","isCorrect":false}],"correctAnswer":"At 17:00","evidenceExcerpt":"The garden closes at 17:00 each day","explanation":"The sign says, \"The garden closes at 17:00 each day\", so the garden closes at 17:00."}]}]}$learne_a2_reading_topic_two_payload_6c1fe5b2a9cb$::jsonb;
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

    SELECT count(*) INTO v_topic_one_count
    FROM topics t
    WHERE t.course_id=v_course_id;
    IF v_topic_one_count <> 1 OR NOT EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.name='Everyday Messages and Emails'
          AND t.order_index=1
    ) THEN
        RAISE EXCEPTION 'Topic 1 must be the only existing source topic';
    END IF;
    SELECT t.id INTO v_topic_one_id
    FROM topics t
    WHERE t.course_id=v_course_id AND t.name='Everyday Messages and Emails'
      AND t.order_index=1
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 1 source changed during preflight';
    END IF;

    SELECT count(*) INTO v_topic_one_revision_count
    FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id;
    IF v_topic_one_revision_count <> 1 THEN
        RAISE EXCEPTION 'The target revision must contain only the Topic 1 snapshot before append';
    END IF;
    SELECT tr.id INTO v_topic_one_revision_id
    FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id AND tr.source_topic_id=v_topic_one_id
      AND tr.name='Everyday Messages and Emails' AND tr.order_index=1
    FOR SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'Topic 1 revision snapshot does not match its source';
    END IF;

    SELECT count(*) INTO v_topic_two_count
    FROM topics t
    WHERE t.course_id=v_course_id AND t.order_index=2;
    IF v_topic_two_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=2
    ) THEN
        RAISE EXCEPTION 'Topic two must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 3 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 3 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 2 THEN
        RAISE EXCEPTION 'Only topic order 2 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,2)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,2)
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
END $a2_reading_topic_two$;
COMMIT;
