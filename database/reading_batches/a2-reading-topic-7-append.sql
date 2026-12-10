-- Review-only append for Homes and Neighbourhoods topic 7; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_seven$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_seven_count INTEGER;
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
    v_payload JSONB := $a2_reading_topic_seven_payload${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"homes-neighbourhoods","topicName":"Homes and Neighbourhoods","topicOrder":7,"lessons":[{"lessonId":"room-rental-description","title":"A Room Rental Description","situation":"room-rental-description","readingText":"Fictional practice room description - Green Lane Flat.\nThe flat has two bedrooms and a living room.\nThe kitchen is beside the living room, and the bathroom is across the hall.\nThe first bedroom has a bed and a wardrobe.\nThe second bedroom has a desk and chair.\nThe shared garden has a table.\nThe flat is four minutes on foot from Oak Street bus stop.\nMonthly rent includes water.\nFor a visit, contact Alex by email.\nVisitors can see the flat on Saturday from 10:00 to 12:00.\nIt is on a quiet street near a bakery.","questions":[{"questionText":"How many bedrooms does the flat have?","knowledgePoint":"room-count","difficulty":"A2","options":[{"text":"Two","isCorrect":true},{"text":"One","isCorrect":false},{"text":"Three","isCorrect":false},{"text":"Four","isCorrect":false}],"correctAnswer":"Two","evidenceExcerpt":"The flat has two bedrooms and a living room.","explanation":"The description says, \"The flat has two bedrooms and a living room.\""},{"questionText":"Where is the kitchen?","knowledgePoint":"room-location","difficulty":"A2","options":[{"text":"Across the hall","isCorrect":false},{"text":"Beside the living room","isCorrect":true},{"text":"Near the bus stop","isCorrect":false},{"text":"In the shared garden","isCorrect":false}],"correctAnswer":"Beside the living room","evidenceExcerpt":"The kitchen is beside the living room, and the bathroom is across the hall.","explanation":"The description says, \"The kitchen is beside the living room, and the bathroom is across the hall.\""},{"questionText":"What furniture is in the first bedroom?","knowledgePoint":"bedroom-features","difficulty":"A2","options":[{"text":"A small desk and a chair","isCorrect":false},{"text":"A table and two chairs","isCorrect":false},{"text":"A bed and a wardrobe","isCorrect":true},{"text":"A sofa and a lamp","isCorrect":false}],"correctAnswer":"A bed and a wardrobe","evidenceExcerpt":"The first bedroom has a bed and a wardrobe.","explanation":"The description says, \"The first bedroom has a bed and a wardrobe.\""},{"questionText":"What is in the second bedroom?","knowledgePoint":"bedroom-features","difficulty":"A2","options":[{"text":"A desk and chair","isCorrect":true},{"text":"A bed and a wardrobe","isCorrect":false},{"text":"A table and two chairs","isCorrect":false},{"text":"A sofa and a lamp","isCorrect":false}],"correctAnswer":"A desk and chair","evidenceExcerpt":"The second bedroom has a desk and chair.","explanation":"The description says, \"The second bedroom has a desk and chair.\""},{"questionText":"What does the shared garden have?","knowledgePoint":"garden-features","difficulty":"A2","options":[{"text":"A small desk and a chair","isCorrect":false},{"text":"A bed and a wardrobe","isCorrect":false},{"text":"A sofa and a lamp","isCorrect":false},{"text":"A table","isCorrect":true}],"correctAnswer":"A table","evidenceExcerpt":"The shared garden has a table.","explanation":"The description says, \"The shared garden has a table.\""},{"questionText":"How far is the flat from Oak Street bus stop?","knowledgePoint":"nearby-distance","difficulty":"A2","options":[{"text":"Two minutes on foot","isCorrect":false},{"text":"Four minutes on foot","isCorrect":true},{"text":"Four minutes by bus","isCorrect":false},{"text":"Ten minutes on foot","isCorrect":false}],"correctAnswer":"Four minutes on foot","evidenceExcerpt":"The flat is four minutes on foot from Oak Street bus stop.","explanation":"The description says, \"The flat is four minutes on foot from Oak Street bus stop.\""},{"questionText":"What does the monthly rent include?","knowledgePoint":"rental-feature","difficulty":"A2","options":[{"text":"Electricity","isCorrect":false},{"text":"Internet","isCorrect":false},{"text":"Water","isCorrect":true},{"text":"Bus tickets","isCorrect":false}],"correctAnswer":"Water","evidenceExcerpt":"Monthly rent includes water.","explanation":"The description says, \"Monthly rent includes water.\""},{"questionText":"How can someone contact Alex?","knowledgePoint":"contact-method","difficulty":"A2","options":[{"text":"By email","isCorrect":true},{"text":"By phone","isCorrect":false},{"text":"At the bus stop","isCorrect":false},{"text":"At the bakery","isCorrect":false}],"correctAnswer":"By email","evidenceExcerpt":"For a visit, contact Alex by email.","explanation":"The description says, \"For a visit, contact Alex by email.\""},{"questionText":"When can visitors see the flat?","knowledgePoint":"viewing-time","difficulty":"A2","options":[{"text":"Friday from 10:00 to 12:00","isCorrect":false},{"text":"Saturday from 8:00 to 10:00","isCorrect":false},{"text":"Sunday from 10:00 to 12:00","isCorrect":false},{"text":"Saturday from 10:00 to 12:00","isCorrect":true}],"correctAnswer":"Saturday from 10:00 to 12:00","evidenceExcerpt":"Visitors can see the flat on Saturday from 10:00 to 12:00.","explanation":"The description says, \"Visitors can see the flat on Saturday from 10:00 to 12:00.\""},{"questionText":"What kind of street is the flat on?","knowledgePoint":"location-feature","difficulty":"A2","options":[{"text":"A busy street","isCorrect":false},{"text":"A quiet street","isCorrect":true},{"text":"A street beside a park","isCorrect":false},{"text":"A street near a school","isCorrect":false}],"correctAnswer":"A quiet street","evidenceExcerpt":"It is on a quiet street near a bakery.","explanation":"The description says, \"It is on a quiet street near a bakery.\""}]},{"lessonId":"neighbourhood-information-page","title":"A Neighbourhood Information Page","situation":"neighbourhood-information-page","readingText":"Fictional practice neighbourhood information - Pine Town.\nMaple Corner Library opens from 9:00 to 18:00 Monday to Friday.\nOn Saturday, it opens from 10:00 to 14:00.\nThe library is beside the bus station and across from Willow Park.\nThe Green Market is a six-minute walk from the library.\nIt opens Tuesday to Sunday from 8:00 to 13:00.\nThe community pool is next to Hill Street Cafe.\nIt opens every day at 7:00 and closes at 19:00.\nThe post office is two blocks east of the bus station.\nCall the information desk at 555-0142.","questions":[{"questionText":"Where is Maple Corner Library?","knowledgePoint":"nearby-place","difficulty":"A2","options":[{"text":"Beside the bus station","isCorrect":true},{"text":"Inside Willow Park","isCorrect":false},{"text":"Next to Hill Street Cafe","isCorrect":false},{"text":"Two blocks east of the market","isCorrect":false}],"correctAnswer":"Beside the bus station","evidenceExcerpt":"The library is beside the bus station and across from Willow Park.","explanation":"The information page says, \"The library is beside the bus station and across from Willow Park.\""},{"questionText":"When does the library open on weekdays?","knowledgePoint":"opening-time","difficulty":"A2","options":[{"text":"At 8:00","isCorrect":false},{"text":"At 9:00","isCorrect":true},{"text":"At 10:00","isCorrect":false},{"text":"At 7:00","isCorrect":false}],"correctAnswer":"At 9:00","evidenceExcerpt":"Maple Corner Library opens from 9:00 to 18:00 Monday to Friday.","explanation":"The information page says, \"Maple Corner Library opens from 9:00 to 18:00 Monday to Friday.\""},{"questionText":"What time does the library close on Saturday?","knowledgePoint":"closing-time","difficulty":"A2","options":[{"text":"At 13:00","isCorrect":false},{"text":"At 18:00","isCorrect":false},{"text":"At 14:00","isCorrect":true},{"text":"At 19:00","isCorrect":false}],"correctAnswer":"At 14:00","evidenceExcerpt":"On Saturday, it opens from 10:00 to 14:00.","explanation":"The information page says, \"On Saturday, it opens from 10:00 to 14:00.\""},{"questionText":"What is across from the library?","knowledgePoint":"nearby-place","difficulty":"A2","options":[{"text":"The Green Market","isCorrect":false},{"text":"The bus station","isCorrect":false},{"text":"Hill Street Cafe","isCorrect":false},{"text":"Willow Park","isCorrect":true}],"correctAnswer":"Willow Park","evidenceExcerpt":"The library is beside the bus station and across from Willow Park.","explanation":"The information page says, \"The library is beside the bus station and across from Willow Park.\""},{"questionText":"How long is the walk from the library to the Green Market?","knowledgePoint":"simple-distance","difficulty":"A2","options":[{"text":"A six-minute walk","isCorrect":true},{"text":"A two-minute walk","isCorrect":false},{"text":"A ten-minute walk","isCorrect":false},{"text":"A six-minute bus ride","isCorrect":false}],"correctAnswer":"A six-minute walk","evidenceExcerpt":"The Green Market is a six-minute walk from the library.","explanation":"The information page says, \"The Green Market is a six-minute walk from the library.\""},{"questionText":"On which days is the Green Market open?","knowledgePoint":"opening-days","difficulty":"A2","options":[{"text":"Monday to Friday","isCorrect":false},{"text":"Tuesday to Sunday","isCorrect":true},{"text":"Saturday and Sunday only","isCorrect":false},{"text":"Every day","isCorrect":false}],"correctAnswer":"Tuesday to Sunday","evidenceExcerpt":"It opens Tuesday to Sunday from 8:00 to 13:00.","explanation":"The information page says, \"It opens Tuesday to Sunday from 8:00 to 13:00.\""},{"questionText":"What are the Green Market's opening hours?","knowledgePoint":"opening-hours","difficulty":"A2","options":[{"text":"7:00 to 19:00","isCorrect":false},{"text":"9:00 to 18:00","isCorrect":false},{"text":"8:00 to 13:00","isCorrect":true},{"text":"10:00 to 14:00","isCorrect":false}],"correctAnswer":"8:00 to 13:00","evidenceExcerpt":"It opens Tuesday to Sunday from 8:00 to 13:00.","explanation":"The information page says, \"It opens Tuesday to Sunday from 8:00 to 13:00.\""},{"questionText":"What place is next to Hill Street Cafe?","knowledgePoint":"nearby-place","difficulty":"A2","options":[{"text":"The post office","isCorrect":false},{"text":"Willow Park","isCorrect":false},{"text":"Maple Corner Library","isCorrect":false},{"text":"The community pool","isCorrect":true}],"correctAnswer":"The community pool","evidenceExcerpt":"The community pool is next to Hill Street Cafe.","explanation":"The information page says, \"The community pool is next to Hill Street Cafe.\""},{"questionText":"What time does the swimming pool close?","knowledgePoint":"closing-time","difficulty":"A2","options":[{"text":"At 19:00","isCorrect":true},{"text":"At 18:00","isCorrect":false},{"text":"At 14:00","isCorrect":false},{"text":"At 13:00","isCorrect":false}],"correctAnswer":"At 19:00","evidenceExcerpt":"It opens every day at 7:00 and closes at 19:00.","explanation":"The information page says, \"It opens every day at 7:00 and closes at 19:00.\""},{"questionText":"How can people ask a question?","knowledgePoint":"contact-details","difficulty":"A2","options":[{"text":"Email the library","isCorrect":false},{"text":"Call the information desk","isCorrect":true},{"text":"Visit the swimming pool","isCorrect":false},{"text":"Ask at the bus station","isCorrect":false}],"correctAnswer":"Call the information desk","evidenceExcerpt":"Call the information desk at 555-0142.","explanation":"The information page says, \"Call the information desk at 555-0142.\""}]},{"lessonId":"directions-to-community-location","title":"Directions to a Community Location","situation":"directions-to-community-location","readingText":"Fictional practice directions to Cedar Community Hall.\nStart at Maple Square, beside the bus station.\nStep 1: From Maple Square, walk past Oak Bakery on Maple Street.\nStep 2: After Oak Bakery, turn left at Red Post Office.\nStep 3: Cross Pine Street and stop beside Cedar Community Hall.\nThe hall is next to Willow Park.\nThe full route is in these written steps; you do not need a map.","questions":[{"questionText":"Where does the route start?","knowledgePoint":"route-start","difficulty":"A2","options":[{"text":"Maple Square","isCorrect":true},{"text":"Oak Bakery","isCorrect":false},{"text":"Willow Park","isCorrect":false},{"text":"Pine Street","isCorrect":false}],"correctAnswer":"Maple Square","evidenceExcerpt":"Start at Maple Square, beside the bus station.","explanation":"The directions say, \"Start at Maple Square, beside the bus station.\""},{"questionText":"What place should you walk past first?","knowledgePoint":"route-landmark","difficulty":"A2","options":[{"text":"Red Post Office","isCorrect":false},{"text":"Oak Bakery","isCorrect":true},{"text":"Willow Park","isCorrect":false},{"text":"Cedar Community Hall","isCorrect":false}],"correctAnswer":"Oak Bakery","evidenceExcerpt":"From Maple Square, walk past Oak Bakery on Maple Street.","explanation":"Step 1 says, \"From Maple Square, walk past Oak Bakery on Maple Street.\""},{"questionText":"What should you do after Oak Bakery?","knowledgePoint":"route-sequence","difficulty":"A2","options":[{"text":"Turn right at the bus station","isCorrect":false},{"text":"Cross Pine Street","isCorrect":false},{"text":"Turn left at the Red Post Office","isCorrect":true},{"text":"Walk into Willow Park","isCorrect":false}],"correctAnswer":"Turn left at the Red Post Office","evidenceExcerpt":"After Oak Bakery, turn left at Red Post Office.","explanation":"Step 2 says, \"After Oak Bakery, turn left at Red Post Office.\""},{"questionText":"Which street do you cross?","knowledgePoint":"route-landmark","difficulty":"A2","options":[{"text":"Oak Street","isCorrect":false},{"text":"Maple Street","isCorrect":false},{"text":"Hill Street","isCorrect":false},{"text":"Pine Street","isCorrect":true}],"correctAnswer":"Pine Street","evidenceExcerpt":"Cross Pine Street and stop beside Cedar Community Hall.","explanation":"Step 3 says, \"Cross Pine Street and stop beside Cedar Community Hall.\""},{"questionText":"What is the destination?","knowledgePoint":"route-destination","difficulty":"A2","options":[{"text":"Cedar Community Hall","isCorrect":true},{"text":"Red Post Office","isCorrect":false},{"text":"Oak Bakery","isCorrect":false},{"text":"Maple Square","isCorrect":false}],"correctAnswer":"Cedar Community Hall","evidenceExcerpt":"Cross Pine Street and stop beside Cedar Community Hall.","explanation":"Step 3 says, \"Cross Pine Street and stop beside Cedar Community Hall.\""},{"questionText":"What place is next to the hall?","knowledgePoint":"destination-location","difficulty":"A2","options":[{"text":"The bus station","isCorrect":false},{"text":"Willow Park","isCorrect":true},{"text":"Oak Bakery","isCorrect":false},{"text":"Red Post Office","isCorrect":false}],"correctAnswer":"Willow Park","evidenceExcerpt":"The hall is next to Willow Park.","explanation":"The directions say, \"The hall is next to Willow Park.\""},{"questionText":"What place is beside Maple Square?","knowledgePoint":"route-start","difficulty":"A2","options":[{"text":"The library","isCorrect":false},{"text":"Willow Park","isCorrect":false},{"text":"The bus station","isCorrect":true},{"text":"Cedar Community Hall","isCorrect":false}],"correctAnswer":"The bus station","evidenceExcerpt":"Start at Maple Square, beside the bus station.","explanation":"The directions say, \"Start at Maple Square, beside the bus station.\""},{"questionText":"Which street is Oak Bakery on?","knowledgePoint":"street-name","difficulty":"A2","options":[{"text":"Pine Street","isCorrect":false},{"text":"Oak Street","isCorrect":false},{"text":"Hill Street","isCorrect":false},{"text":"Maple Street","isCorrect":true}],"correctAnswer":"Maple Street","evidenceExcerpt":"From Maple Square, walk past Oak Bakery on Maple Street.","explanation":"Step 1 says, \"From Maple Square, walk past Oak Bakery on Maple Street.\""},{"questionText":"Which landmark is at the left turn?","knowledgePoint":"route-landmark","difficulty":"A2","options":[{"text":"Red Post Office","isCorrect":true},{"text":"Oak Bakery","isCorrect":false},{"text":"Willow Park","isCorrect":false},{"text":"The bus station","isCorrect":false}],"correctAnswer":"Red Post Office","evidenceExcerpt":"After Oak Bakery, turn left at Red Post Office.","explanation":"Step 2 says, \"After Oak Bakery, turn left at Red Post Office.\""},{"questionText":"Do you need a map for this route?","knowledgePoint":"route-purpose","difficulty":"A2","options":[{"text":"Yes, a town map","isCorrect":false},{"text":"Yes, a street map","isCorrect":false},{"text":"No map","isCorrect":true},{"text":"Yes, a bus map","isCorrect":false}],"correctAnswer":"No map","evidenceExcerpt":"The full route is in these written steps; you do not need a map.","explanation":"The directions say, \"The full route is in these written steps; you do not need a map.\""}]},{"lessonId":"neighbourhood-noticeboard","title":"A Neighbourhood Noticeboard","situation":"neighbourhood-noticeboard","readingText":"Fictional practice neighbourhood noticeboard - Willow Park.\nThe Maple Street Neighbourhood Group will hold a book exchange on Sunday.\nIt starts at 11:00 and ends at 13:00 in the room beside the park gate.\nBring one book to share, or come to read.\nTea and water will be on the welcome table.\nThere is no entry fee.\nTo ask a question, email Nina before Friday.\nThe event is open to everyone in the neighbourhood.","questions":[{"questionText":"What event will the group hold?","knowledgePoint":"event-purpose","difficulty":"A2","options":[{"text":"A book exchange","isCorrect":true},{"text":"A music class","isCorrect":false},{"text":"A food market","isCorrect":false},{"text":"A garden sale","isCorrect":false}],"correctAnswer":"A book exchange","evidenceExcerpt":"The Maple Street Neighbourhood Group will hold a book exchange on Sunday.","explanation":"The notice says, \"The Maple Street Neighbourhood Group will hold a book exchange on Sunday.\""},{"questionText":"On which day is the book exchange?","knowledgePoint":"event-day","difficulty":"A2","options":[{"text":"Saturday","isCorrect":false},{"text":"Sunday","isCorrect":true},{"text":"Monday","isCorrect":false},{"text":"Friday","isCorrect":false}],"correctAnswer":"Sunday","evidenceExcerpt":"The Maple Street Neighbourhood Group will hold a book exchange on Sunday.","explanation":"The notice says, \"The Maple Street Neighbourhood Group will hold a book exchange on Sunday.\""},{"questionText":"What time does the event start?","knowledgePoint":"event-start-time","difficulty":"A2","options":[{"text":"At 10:00","isCorrect":false},{"text":"At 13:00","isCorrect":false},{"text":"At 11:00","isCorrect":true},{"text":"At 12:00","isCorrect":false}],"correctAnswer":"At 11:00","evidenceExcerpt":"It starts at 11:00 and ends at 13:00 in the room beside the park gate.","explanation":"The notice says, \"It starts at 11:00 and ends at 13:00 in the room beside the park gate.\""},{"questionText":"What time does the event end?","knowledgePoint":"event-end-time","difficulty":"A2","options":[{"text":"At 13:00","isCorrect":true},{"text":"At 11:00","isCorrect":false},{"text":"At 14:00","isCorrect":false},{"text":"At 12:00","isCorrect":false}],"correctAnswer":"At 13:00","evidenceExcerpt":"It starts at 11:00 and ends at 13:00 in the room beside the park gate.","explanation":"The notice says, \"It starts at 11:00 and ends at 13:00 in the room beside the park gate.\""},{"questionText":"Where will the event take place?","knowledgePoint":"event-location","difficulty":"A2","options":[{"text":"In the library","isCorrect":false},{"text":"At the bus station","isCorrect":false},{"text":"In the room beside the park gate","isCorrect":true},{"text":"At the swimming pool","isCorrect":false}],"correctAnswer":"In the room beside the park gate","evidenceExcerpt":"It starts at 11:00 and ends at 13:00 in the room beside the park gate.","explanation":"The notice says, \"It starts at 11:00 and ends at 13:00 in the room beside the park gate.\""},{"questionText":"What can a visitor bring to share?","knowledgePoint":"event-instructions","difficulty":"A2","options":[{"text":"One book","isCorrect":true},{"text":"A cup of tea","isCorrect":false},{"text":"A garden chair","isCorrect":false},{"text":"A park map","isCorrect":false}],"correctAnswer":"One book","evidenceExcerpt":"Bring one book to share, or come to read.","explanation":"The notice says, \"Bring one book to share, or come to read.\""},{"questionText":"Can someone come without bringing a book?","knowledgePoint":"event-instructions","difficulty":"A2","options":[{"text":"No, a book is required","isCorrect":false},{"text":"They may come to read","isCorrect":true},{"text":"No, only group members can come","isCorrect":false},{"text":"Yes, but only before 10:00","isCorrect":false}],"correctAnswer":"They may come to read","evidenceExcerpt":"Bring one book to share, or come to read.","explanation":"The notice says, \"Bring one book to share, or come to read.\""},{"questionText":"What will be on the welcome table?","knowledgePoint":"event-details","difficulty":"A2","options":[{"text":"Books and maps","isCorrect":false},{"text":"Fruit and bread","isCorrect":false},{"text":"Tea and water","isCorrect":true},{"text":"Cups and flowers","isCorrect":false}],"correctAnswer":"Tea and water","evidenceExcerpt":"Tea and water will be on the welcome table.","explanation":"The notice says, \"Tea and water will be on the welcome table.\""},{"questionText":"Is there an entry fee?","knowledgePoint":"event-cost","difficulty":"A2","options":[{"text":"Yes, one dollar","isCorrect":false},{"text":"Yes, for each book","isCorrect":false},{"text":"Yes, for tea","isCorrect":false},{"text":"No entry fee","isCorrect":true}],"correctAnswer":"No entry fee","evidenceExcerpt":"There is no entry fee.","explanation":"The notice says, \"There is no entry fee.\""},{"questionText":"When should people email Nina with a question?","knowledgePoint":"contact-deadline","difficulty":"A2","options":[{"text":"Before Friday","isCorrect":true},{"text":"On Sunday evening","isCorrect":false},{"text":"After the event","isCorrect":false},{"text":"On Monday morning","isCorrect":false}],"correctAnswer":"Before Friday","evidenceExcerpt":"To ask a question, email Nina before Friday.","explanation":"The notice says, \"To ask a question, email Nina before Friday.\""}]}]}$a2_reading_topic_seven_payload$::jsonb;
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
    IF v_source_topic_count <> 6 THEN
        RAISE EXCEPTION 'Topics 1 to 6 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans'),
                (5,'Shopping and Product Information'),
                (6,'Food, Menus, and Recipes')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 6 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 6 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 6 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans'),
            (5,'Shopping and Product Information'),
            (6,'Food, Menus, and Recipes')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 6 THEN
        RAISE EXCEPTION 'Topics 1 to 6 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_seven_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=7;
    IF v_topic_seven_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=7
    ) THEN
        RAISE EXCEPTION 'Topic seven must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 8 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 8 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 7 THEN
        RAISE EXCEPTION 'Only topic order 7 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,7)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,7)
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
END $a2_reading_topic_seven$;
COMMIT;
