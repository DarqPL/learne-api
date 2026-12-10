-- Review-only append for Short Stories and Personal Experiences topic 10; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_ten$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_ten_count INTEGER;
    v_source_lesson_count INTEGER;
    v_source_question_count INTEGER;
    v_source_option_count INTEGER;
    v_snapshot_topic_count INTEGER;
    v_snapshot_lesson_count INTEGER;
    v_snapshot_question_count INTEGER;
    v_snapshot_option_count INTEGER;
    v_lesson_match_count INTEGER;
    v_question_match_count INTEGER;
    v_option_match_count INTEGER;
    v_keyed_question_count INTEGER;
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
    v_payload JSONB := $a2_reading_topic_ten_payload${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"short-stories-personal-experiences","topicName":"Short Stories and Personal Experiences","topicOrder":10,"lessons":[{"lessonId":"new-neighbours-first-week","title":"A New Neighbour's First Week","situation":"new-neighbour-first-week","readingText":"Fictional practice story. On Monday, new neighbour Sam moved into a small flat beside Lee's home. Lee saw two boxes by the door and offered a hand. Sam carried one box upstairs while Lee held the door open. On Tuesday, Lee left a welcome note with a map of the local park near their homes. Sam read it after work and thanked Lee on Wednesday. On Friday, they walked to the park together. Sam learned that the short path began beside the bakery. By Friday, Sam and Lee were friendly neighbours who had talked on three different days.","questions":[{"questionText":"What is the story mainly about?","knowledgePoint":"main_idea","difficulty":"A2","options":[{"text":"Sam and Lee were friendly neighbours","isCorrect":true},{"text":"Sam and Lee worked at the bakery","isCorrect":false},{"text":"Lee moved into a new flat","isCorrect":false},{"text":"The park closed on Friday","isCorrect":false}],"correctAnswer":"Sam and Lee were friendly neighbours","evidenceExcerpt":"By Friday, Sam and Lee were friendly neighbours who had talked on three different days.","explanation":"By Friday, Sam and Lee were friendly neighbours who had talked on three different days."},{"questionText":"When did Sam move into the flat?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"On Tuesday","isCorrect":false},{"text":"On Monday","isCorrect":true},{"text":"On Wednesday","isCorrect":false},{"text":"On Friday","isCorrect":false}],"correctAnswer":"On Monday","evidenceExcerpt":"On Monday, new neighbour Sam moved into a small flat beside Lee's home.","explanation":"On Monday, new neighbour Sam moved into a small flat beside Lee's home."},{"questionText":"How many boxes did Lee see by the door?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"One box","isCorrect":false},{"text":"Three boxes","isCorrect":false},{"text":"Two boxes","isCorrect":true},{"text":"Four boxes","isCorrect":false}],"correctAnswer":"Two boxes","evidenceExcerpt":"Lee saw two boxes by the door and offered a hand.","explanation":"Lee saw two boxes by the door and offered a hand."},{"questionText":"What did Sam carry upstairs?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"One box","isCorrect":true},{"text":"A table","isCorrect":false},{"text":"A park map","isCorrect":false},{"text":"Two chairs","isCorrect":false}],"correctAnswer":"One box","evidenceExcerpt":"Sam carried one box upstairs while Lee held the door open.","explanation":"Sam carried one box upstairs while Lee held the door open."},{"questionText":"What does the word \"it\" refer to when Sam read it?","knowledgePoint":"reference","difficulty":"A2","options":[{"text":"The short path","isCorrect":false},{"text":"The bakery","isCorrect":false},{"text":"The welcome note","isCorrect":true},{"text":"The flat","isCorrect":false}],"correctAnswer":"The welcome note","evidenceExcerpt":"On Tuesday, Lee left a welcome note with a map of the local park near their homes. Sam read it after work and thanked Lee on Wednesday.","explanation":"On Tuesday, Lee left a welcome note with a map of the local park near their homes. Sam read it after work and thanked Lee on Wednesday."},{"questionText":"What can the reader infer from Lee's note and their later walk?","knowledgePoint":"supported_inference","difficulty":"A2","options":[{"text":"Sam and Lee were beginning to know each other","isCorrect":true},{"text":"They lived in the same flat","isCorrect":false},{"text":"They worked at the park","isCorrect":false},{"text":"They met at the bakery every day","isCorrect":false}],"correctAnswer":"Sam and Lee were beginning to know each other","evidenceExcerpt":"On Tuesday, Lee left a welcome note with a map of the local park near their homes. Sam read it after work and thanked Lee on Wednesday. On Friday, they walked to the park together. Sam learned that the short path began beside the bakery. By Friday, Sam and Lee were friendly neighbours who had talked on three different days.","explanation":"On Tuesday, Lee left a welcome note with a map of the local park near their homes. Sam read it after work and thanked Lee on Wednesday. On Friday, they walked to the park together. Sam learned that the short path began beside the bakery. By Friday, Sam and Lee were friendly neighbours who had talked on three different days. Their repeated conversations and shared walk suggest that they were beginning to know each other."},{"questionText":"Where did the short path begin?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Beside Lee's door","isCorrect":false},{"text":"Near the flat","isCorrect":false},{"text":"Beside the bakery","isCorrect":true},{"text":"Behind the park","isCorrect":false}],"correctAnswer":"Beside the bakery","evidenceExcerpt":"Sam learned that the short path began beside the bakery.","explanation":"Sam learned that the short path began beside the bakery."},{"questionText":"When did Sam and Lee walk to the park?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"On Monday","isCorrect":false},{"text":"On Tuesday","isCorrect":false},{"text":"On Wednesday","isCorrect":false},{"text":"On Friday","isCorrect":true}],"correctAnswer":"On Friday","evidenceExcerpt":"On Friday, they walked to the park together.","explanation":"On Friday, they walked to the park together."},{"questionText":"What did Lee's note include?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"A bus ticket","isCorrect":false},{"text":"A map of the local park","isCorrect":true},{"text":"A bakery menu","isCorrect":false},{"text":"A list of flat numbers","isCorrect":false}],"correctAnswer":"A map of the local park","evidenceExcerpt":"On Tuesday, Lee left a welcome note with a map of the local park near their homes.","explanation":"On Tuesday, Lee left a welcome note with a map of the local park near their homes."},{"questionText":"In the note, what does \"local\" mean?","knowledgePoint":"vocabulary_in_context","difficulty":"A2","options":[{"text":"Far from their homes","isCorrect":false},{"text":"Near their homes","isCorrect":true},{"text":"Inside the flat","isCorrect":false},{"text":"Beside the bakery door","isCorrect":false}],"correctAnswer":"Near their homes","evidenceExcerpt":"On Tuesday, Lee left a welcome note with a map of the local park near their homes.","explanation":"On Tuesday, Lee left a welcome note with a map of the local park near their homes."}]},{"lessonId":"day-trip-that-changed","title":"A Day Trip That Changed","situation":"day-trip-that-changed","readingText":"Fictional practice story. Noor planned a day trip to the lake with her cousin Eli. They packed lunch and left home at 8:00. At the bus stop, they read that the lake bus was not running, so Noor changed the plan. Noor found a train to Hill Farm on the town map. They took the 9:15 train to Hill Farm and walked to a garden near the station. After lunch, rain began, so they visited the covered museum, a dry place to spend the afternoon. They returned home by train at 17:00.","questions":[{"questionText":"What is the main change in Noor's day trip?","knowledgePoint":"main_idea","difficulty":"A2","options":[{"text":"Noor changed the plan when the lake bus was not running","isCorrect":true},{"text":"Eli stayed at home all day","isCorrect":false},{"text":"They went to the lake by car","isCorrect":false},{"text":"The museum closed before lunch","isCorrect":false}],"correctAnswer":"Noor changed the plan when the lake bus was not running","evidenceExcerpt":"At the bus stop, they read that the lake bus was not running, so Noor changed the plan.","explanation":"At the bus stop, they read that the lake bus was not running, so Noor changed the plan."},{"questionText":"Where did Noor first plan to go?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"To Hill Farm","isCorrect":false},{"text":"To the lake","isCorrect":true},{"text":"To the town museum","isCorrect":false},{"text":"To the library","isCorrect":false}],"correctAnswer":"To the lake","evidenceExcerpt":"Noor planned a day trip to the lake with her cousin Eli.","explanation":"Noor planned a day trip to the lake with her cousin Eli."},{"questionText":"Who went on the trip with Noor?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Her neighbour Lee","isCorrect":false},{"text":"Her brother Sam","isCorrect":false},{"text":"Her cousin Eli","isCorrect":true},{"text":"Her teacher Ana","isCorrect":false}],"correctAnswer":"Her cousin Eli","evidenceExcerpt":"Noor planned a day trip to the lake with her cousin Eli.","explanation":"Noor planned a day trip to the lake with her cousin Eli."},{"questionText":"What time did Noor and Eli leave home?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"8:00","isCorrect":true},{"text":"9:15","isCorrect":false},{"text":"12:00","isCorrect":false},{"text":"17:00","isCorrect":false}],"correctAnswer":"8:00","evidenceExcerpt":"They packed lunch and left home at 8:00.","explanation":"They packed lunch and left home at 8:00."},{"questionText":"What did Noor do after reading the bus sign?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"She called the museum","isCorrect":false},{"text":"She found a train on the town map","isCorrect":true},{"text":"She went back to bed","isCorrect":false},{"text":"She bought another lunch","isCorrect":false}],"correctAnswer":"She found a train on the town map","evidenceExcerpt":"Noor found a train to Hill Farm on the town map.","explanation":"Noor found a train to Hill Farm on the town map."},{"questionText":"Where did the train take them?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"To Pine Court","isCorrect":false},{"text":"To the lake","isCorrect":false},{"text":"To Hill Farm","isCorrect":true},{"text":"To the bakery","isCorrect":false}],"correctAnswer":"To Hill Farm","evidenceExcerpt":"Noor found a train to Hill Farm on the town map.","explanation":"Noor found a train to Hill Farm on the town map."},{"questionText":"What can the reader infer from the bus sign and Noor's map search?","knowledgePoint":"supported_inference","difficulty":"A2","options":[{"text":"Noor found a train when the lake bus was not running","isCorrect":true},{"text":"It was beside the lake","isCorrect":false},{"text":"It was open only in the morning","isCorrect":false},{"text":"It had no roof","isCorrect":false}],"correctAnswer":"Noor found a train when the lake bus was not running","evidenceExcerpt":"At the bus stop, they read that the lake bus was not running, so Noor changed the plan. Noor found a train to Hill Farm on the town map.","explanation":"At the bus stop, they read that the lake bus was not running, so Noor changed the plan. Noor found a train to Hill Farm on the town map. These details show that Noor found a train when the lake bus was not running."},{"questionText":"What did Noor and Eli do after the rain began?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"They walked to the lake","isCorrect":false},{"text":"They returned home at once","isCorrect":false},{"text":"They visited the museum","isCorrect":true},{"text":"They waited at the bus stop","isCorrect":false}],"correctAnswer":"They visited the museum","evidenceExcerpt":"After lunch, rain began, so they visited the covered museum, a dry place to spend the afternoon.","explanation":"After lunch, rain began, so they visited the covered museum, a dry place to spend the afternoon."},{"questionText":"Which word describes the museum as a dry place?","knowledgePoint":"vocabulary_in_context","difficulty":"A2","options":[{"text":"Small","isCorrect":false},{"text":"Covered","isCorrect":true},{"text":"Saturday","isCorrect":false},{"text":"Running","isCorrect":false}],"correctAnswer":"Covered","evidenceExcerpt":"After lunch, rain began, so they visited the covered museum, a dry place to spend the afternoon.","explanation":"After lunch, rain began, so they visited the covered museum, a dry place to spend the afternoon."},{"questionText":"What time did Noor and Eli return home?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"8:00","isCorrect":false},{"text":"9:15","isCorrect":false},{"text":"15:00","isCorrect":false},{"text":"17:00","isCorrect":true}],"correctAnswer":"17:00","evidenceExcerpt":"They returned home by train at 17:00.","explanation":"They returned home by train at 17:00."}]},{"lessonId":"learning-a-new-skill","title":"Learning a New Skill","situation":"learning-a-new-skill","readingText":"Fictional practice story. Every Thursday, Ana joined a beginner knitting class in the library room. At first, she dropped the yarn and started her scarf again. Her teacher showed her how to hold the needles. After class, Ana practised for ten minutes at home. The next week, she made four short blue squares without help. Ana learned to knit and made a small blanket by connecting, or joining, four squares with a simple stitch. Ana gave the finished blanket to the library room's story corner. The group displayed it beside the books.","questions":[{"questionText":"What is the central idea of Ana's story?","knowledgePoint":"main_idea","difficulty":"A2","options":[{"text":"Ana learned to knit and made a small blanket","isCorrect":true},{"text":"Ana opened a new library","isCorrect":false},{"text":"The teacher learned to read","isCorrect":false},{"text":"The story corner closed","isCorrect":false}],"correctAnswer":"Ana learned to knit and made a small blanket","evidenceExcerpt":"Ana learned to knit and made a small blanket by connecting, or joining, four squares with a simple stitch.","explanation":"Ana learned to knit and made a small blanket by connecting, or joining, four squares with a simple stitch."},{"questionText":"On which day did Ana go to the class?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Every Tuesday","isCorrect":false},{"text":"Every Thursday","isCorrect":true},{"text":"Every Friday","isCorrect":false},{"text":"Every Sunday","isCorrect":false}],"correctAnswer":"Every Thursday","evidenceExcerpt":"Every Thursday, Ana joined a beginner knitting class in the library room.","explanation":"Every Thursday, Ana joined a beginner knitting class in the library room."},{"questionText":"Where was the knitting class?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"In the town museum","isCorrect":false},{"text":"In the story corner","isCorrect":false},{"text":"In the library room","isCorrect":true},{"text":"In Ana's flat","isCorrect":false}],"correctAnswer":"In the library room","evidenceExcerpt":"Every Thursday, Ana joined a beginner knitting class in the library room.","explanation":"Every Thursday, Ana joined a beginner knitting class in the library room."},{"questionText":"What did Ana drop at first?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"The needles","isCorrect":false},{"text":"The yarn","isCorrect":true},{"text":"The blanket","isCorrect":false},{"text":"The books","isCorrect":false}],"correctAnswer":"The yarn","evidenceExcerpt":"At first, she dropped the yarn and started her scarf again.","explanation":"At first, she dropped the yarn and started her scarf again."},{"questionText":"What did Ana's teacher show her?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"How to hold the needles","isCorrect":true},{"text":"How to find the museum","isCorrect":false},{"text":"How to make a paper map","isCorrect":false},{"text":"How to open the story corner","isCorrect":false}],"correctAnswer":"How to hold the needles","evidenceExcerpt":"Her teacher showed her how to hold the needles.","explanation":"Her teacher showed her how to hold the needles."},{"questionText":"How long did Ana practise at home after class?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"For five minutes","isCorrect":false},{"text":"For twenty minutes","isCorrect":false},{"text":"For ten minutes","isCorrect":true},{"text":"For one hour","isCorrect":false}],"correctAnswer":"For ten minutes","evidenceExcerpt":"After class, Ana practised for ten minutes at home.","explanation":"After class, Ana practised for ten minutes at home."},{"questionText":"What can the reader infer about Ana's progress after practising at home?","knowledgePoint":"supported_inference","difficulty":"A2","options":[{"text":"Ana made progress with knitting","isCorrect":true},{"text":"Ana stopped going to the library","isCorrect":false},{"text":"Ana taught the teacher how to knit","isCorrect":false},{"text":"Ana made the blanket before the class","isCorrect":false}],"correctAnswer":"Ana made progress with knitting","evidenceExcerpt":"Every Thursday, Ana joined a beginner knitting class in the library room. At first, she dropped the yarn and started her scarf again. Her teacher showed her how to hold the needles. After class, Ana practised for ten minutes at home. The next week, she made four short blue squares without help.","explanation":"Every Thursday, Ana joined a beginner knitting class in the library room. At first, she dropped the yarn and started her scarf again. Her teacher showed her how to hold the needles. After class, Ana practised for ten minutes at home. The next week, she made four short blue squares without help. The change from dropping yarn to making squares without help shows Ana made progress with knitting."},{"questionText":"What colour were the squares Ana made?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Red","isCorrect":false},{"text":"Green","isCorrect":false},{"text":"Blue","isCorrect":true},{"text":"Yellow","isCorrect":false}],"correctAnswer":"Blue","evidenceExcerpt":"The next week, she made four short blue squares without help.","explanation":"The next week, she made four short blue squares without help."},{"questionText":"In the story, what does \"connected\" mean?","knowledgePoint":"vocabulary_in_context","difficulty":"A2","options":[{"text":"Joining","isCorrect":true},{"text":"Dropping","isCorrect":false},{"text":"Displaying","isCorrect":false},{"text":"Starting","isCorrect":false}],"correctAnswer":"Joining","evidenceExcerpt":"Ana learned to knit and made a small blanket by connecting, or joining, four squares with a simple stitch.","explanation":"Ana learned to knit and made a small blanket by connecting, or joining, four squares with a simple stitch."},{"questionText":"What does \"it\" refer to in the sentence about the books?","knowledgePoint":"reference","difficulty":"A2","options":[{"text":"The yarn","isCorrect":false},{"text":"The finished blanket","isCorrect":true},{"text":"The library room","isCorrect":false},{"text":"The stitch","isCorrect":false}],"correctAnswer":"The finished blanket","evidenceExcerpt":"Ana gave the finished blanket to the library room's story corner. The group displayed it beside the books.","explanation":"Ana gave the finished blanket to the library room's story corner. The group displayed it beside the books."}]},{"lessonId":"memorable-family-community-day","title":"A Memorable Family or Community Day","situation":"memorable-family-community-day","readingText":"Fictional practice story. On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings. Mika and her brother Jo set paper plates on one table. Their neighbour Rosa brought fruit from the shared garden. At noon, light rain started, so everyone moved the food under the community room roof. They ate lunch there while rain fell outside. After lunch, Jo and Rosa packed the empty plates. The group watched a short film in the room, and everyone clapped when it ended. Before leaving, each family added one picture to a thank-you board.","questions":[{"questionText":"What was the main event in the story?","knowledgePoint":"main_idea","difficulty":"A2","options":[{"text":"A courtyard picnic for residents","isCorrect":true},{"text":"A knitting class in a library","isCorrect":false},{"text":"A train trip to a farm","isCorrect":false},{"text":"A new shop opening","isCorrect":false}],"correctAnswer":"A courtyard picnic for residents","evidenceExcerpt":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings.","explanation":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings."},{"questionText":"Where did the residents plan the picnic?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"At the town museum","isCorrect":false},{"text":"In the open space between their buildings","isCorrect":true},{"text":"Beside the bakery","isCorrect":false},{"text":"In the library room","isCorrect":false}],"correctAnswer":"In the open space between their buildings","evidenceExcerpt":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings.","explanation":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings."},{"questionText":"Who brought fruit from the shared garden?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Mika","isCorrect":false},{"text":"Jo","isCorrect":false},{"text":"Rosa","isCorrect":true},{"text":"Ana","isCorrect":false}],"correctAnswer":"Rosa","evidenceExcerpt":"Their neighbour Rosa brought fruit from the shared garden.","explanation":"Their neighbour Rosa brought fruit from the shared garden."},{"questionText":"What happened at noon?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"The film ended","isCorrect":false},{"text":"The families left","isCorrect":false},{"text":"Light rain started","isCorrect":true},{"text":"The garden opened","isCorrect":false}],"correctAnswer":"Light rain started","evidenceExcerpt":"At noon, light rain started, so everyone moved the food under the community room roof.","explanation":"At noon, light rain started, so everyone moved the food under the community room roof."},{"questionText":"What can the reader infer about the picnic after the rain started?","knowledgePoint":"supported_inference","difficulty":"A2","options":[{"text":"The picnic continued after the rain started","isCorrect":true},{"text":"It was beside the train station","isCorrect":false},{"text":"It was where Rosa grew the fruit","isCorrect":false},{"text":"It was open only at noon","isCorrect":false}],"correctAnswer":"The picnic continued after the rain started","evidenceExcerpt":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings. Mika and her brother Jo set paper plates on one table. Their neighbour Rosa brought fruit from the shared garden. At noon, light rain started, so everyone moved the food under the community room roof. They ate lunch there while rain fell outside. After lunch, Jo and Rosa packed the empty plates. The group watched a short film in the room, and everyone clapped when it ended.","explanation":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings. Mika and her brother Jo set paper plates on one table. Their neighbour Rosa brought fruit from the shared garden. At noon, light rain started, so everyone moved the food under the community room roof. They ate lunch there while rain fell outside. After lunch, Jo and Rosa packed the empty plates. The group watched a short film in the room, and everyone clapped when it ended. Since lunch and the film happened after the move, the picnic continued after the rain started."},{"questionText":"What does \"courtyard\" mean in this story?","knowledgePoint":"vocabulary_in_context","difficulty":"A2","options":[{"text":"A room under a library","isCorrect":false},{"text":"An open space between their buildings","isCorrect":true},{"text":"A path beside a bakery","isCorrect":false},{"text":"A train stop near a farm","isCorrect":false}],"correctAnswer":"An open space between their buildings","evidenceExcerpt":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings.","explanation":"On Sunday, the residents of Pine Court planned a courtyard picnic, in the open space between their buildings."},{"questionText":"Who packed the empty plates after lunch?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"Mika and Ana","isCorrect":false},{"text":"Jo and Rosa","isCorrect":true},{"text":"Sam and Lee","isCorrect":false},{"text":"Noor and Eli","isCorrect":false}],"correctAnswer":"Jo and Rosa","evidenceExcerpt":"After lunch, Jo and Rosa packed the empty plates.","explanation":"After lunch, Jo and Rosa packed the empty plates."},{"questionText":"What did the group do after lunch?","knowledgePoint":"event_sequence","difficulty":"A2","options":[{"text":"They watched a short film","isCorrect":true},{"text":"They took the train home","isCorrect":false},{"text":"They made a blue blanket","isCorrect":false},{"text":"They went to the lake","isCorrect":false}],"correctAnswer":"They watched a short film","evidenceExcerpt":"The group watched a short film in the room, and everyone clapped when it ended.","explanation":"The group watched a short film in the room, and everyone clapped when it ended."},{"questionText":"How did everyone react when the film ended?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"They waved goodbye","isCorrect":false},{"text":"They started singing","isCorrect":false},{"text":"Everyone clapped","isCorrect":true},{"text":"They left the room","isCorrect":false}],"correctAnswer":"Everyone clapped","evidenceExcerpt":"The group watched a short film in the room, and everyone clapped when it ended.","explanation":"The group watched a short film in the room, and everyone clapped when it ended."},{"questionText":"What did each family add before leaving?","knowledgePoint":"explicit_detail","difficulty":"A2","options":[{"text":"One picture to a thank-you board","isCorrect":true},{"text":"A map to the community room","isCorrect":false},{"text":"A plate to the shared garden","isCorrect":false},{"text":"A film to the courtyard","isCorrect":false}],"correctAnswer":"One picture to a thank-you board","evidenceExcerpt":"Before leaving, each family added one picture to a thank-you board.","explanation":"Before leaving, each family added one picture to a thank-you board."}]}]}$a2_reading_topic_ten_payload$::jsonb;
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
    IF v_source_topic_count <> 9 THEN
        RAISE EXCEPTION 'Topics 1 to 9 must be the only existing source topics';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 9 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 9 before append';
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
                (8,'Study and Work Texts'),
                (9,'Appointments and Health Information')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 9 THEN
        RAISE EXCEPTION 'Topics 1 to 9 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_ten_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=10;
    IF v_topic_ten_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=10
    ) THEN
        RAISE EXCEPTION 'Topic ten must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index>10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index>10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 10 THEN
        RAISE EXCEPTION 'Only topic order 10 can be appended by this script';
    END IF;

    SELECT count(*) INTO v_source_lesson_count
    FROM lessons l JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_option_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    IF v_source_lesson_count <> 36 OR v_source_question_count <> 360
       OR v_source_option_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 source lesson, question, or option totals do not match';
    END IF;

    SELECT count(*) INTO v_snapshot_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_lesson_count
    FROM lesson_revisions lr
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_question_count
    FROM question_revisions qr
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_option_count
    FROM question_option_revisions qor
    JOIN question_revisions qr ON qr.id=qor.question_revision_id
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    IF v_snapshot_topic_count <> 9 OR v_snapshot_lesson_count <> 36
       OR v_snapshot_question_count <> 360 OR v_snapshot_option_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 revision snapshot totals do not match';
    END IF;

    SELECT count(*) INTO v_lesson_match_count
    FROM lessons l
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    WHERE lr.teacher_id=l.teacher_id AND lr.title=l.title
      AND lr.description IS NOT DISTINCT FROM l.description
      AND lr.content IS NOT DISTINCT FROM l.content AND lr.skill_type=l.skill_type
      AND lr.audio_url IS NOT DISTINCT FROM l.audio_url
      AND lr.audio_public_id IS NOT DISTINCT FROM l.audio_public_id
      AND lr.order_index=l.order_index AND lr.xp_reward=l.xp_reward
      AND lr.is_placement_test=l.is_placement_test;
    IF v_lesson_match_count <> 36 THEN
        RAISE EXCEPTION 'Topics 1 to 9 lesson snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_question_match_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    JOIN question_revisions qr ON qr.lesson_revision_id=lr.id AND qr.source_question_id=q.id
    WHERE qr.teacher_id=q.teacher_id AND qr.type=q.type
      AND qr.question_text=q.question_text
      AND qr.explanation IS NOT DISTINCT FROM q.explanation
      AND qr.correct_answer IS NOT DISTINCT FROM q.correct_answer
      AND qr.knowledge_point IS NOT DISTINCT FROM q.knowledge_point
      AND qr.order_index=q.order_index AND qr.difficulty=q.difficulty
      AND qr.xp_reward=q.xp_reward;
    IF v_question_match_count <> 360 THEN
        RAISE EXCEPTION 'Topics 1 to 9 question snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_option_match_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id AND t.course_id=v_course_id
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
    JOIN lesson_revisions lr ON lr.topic_revision_id=tr.id AND lr.source_lesson_id=l.id
    JOIN question_revisions qr ON qr.lesson_revision_id=lr.id AND qr.source_question_id=q.id
    JOIN question_option_revisions qor
      ON qor.question_revision_id=qr.id AND qor.source_option_id=qo.id
    WHERE qor.option_text=qo.option_text AND qor.is_correct=qo.is_correct
      AND qor.order_index=qo.order_index;
    IF v_option_match_count <> 1440 THEN
        RAISE EXCEPTION 'Topics 1 to 9 option snapshots do not match their source rows';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,10)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,10)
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

    SELECT count(*) INTO v_source_topic_count
    FROM topics t WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_lesson_count
    FROM lessons l JOIN topics t ON t.id=l.topic_id WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_source_option_count
    FROM question_options qo
    JOIN questions q ON q.id=qo.question_id
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id;
    SELECT count(*) INTO v_snapshot_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_lesson_count
    FROM lesson_revisions lr
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_question_count
    FROM question_revisions qr
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    SELECT count(*) INTO v_snapshot_option_count
    FROM question_option_revisions qor
    JOIN question_revisions qr ON qr.id=qor.question_revision_id
    JOIN lesson_revisions lr ON lr.id=qr.lesson_revision_id
    JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
    WHERE tr.revision_id=v_revision_id;
    IF v_source_topic_count <> 10 OR v_snapshot_topic_count <> 10
       OR v_source_lesson_count <> 40 OR v_snapshot_lesson_count <> 40
       OR v_source_question_count <> 400 OR v_snapshot_question_count <> 400
       OR v_source_option_count <> 1600 OR v_snapshot_option_count <> 1600 THEN
        RAISE EXCEPTION 'Post-append source or revision snapshot totals do not match';
    END IF;

    SELECT count(*) INTO v_keyed_question_count
    FROM questions q
    JOIN lessons l ON l.id=q.lesson_id
    JOIN topics t ON t.id=l.topic_id
    WHERE t.course_id=v_course_id
      AND (SELECT count(*) FROM question_options qo WHERE qo.question_id=q.id)=4
      AND (SELECT count(*) FROM question_options qo
           WHERE qo.question_id=q.id AND qo.is_correct)=1
      AND EXISTS (
          SELECT 1 FROM question_options qo
          WHERE qo.question_id=q.id AND qo.is_correct
            AND qo.option_text=q.correct_answer
      );
    IF v_keyed_question_count <> 400 THEN
        RAISE EXCEPTION 'Every course question must have four options and one matching correct answer';
    END IF;
END $a2_reading_topic_ten$;
COMMIT;
