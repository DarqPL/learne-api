-- Review-only append for Food, Menus, and Recipes topic 6; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_six$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_six_count INTEGER;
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
    v_payload JSONB := $learne_a2_reading_topic_six_payload_98b41ce72765${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"food-menus-recipes","topicName":"Food, Menus, and Recipes","topicOrder":6,"lessons":[{"lessonId":"cafe-menu","title":"A Café Menu","situation":"cafe-menu","readingText":"Fictional practice cafe menu - Maple Corner Cafe.\nToday the cafe serves four simple items.\nThe tomato soup cup has tomato pieces and rice, and costs $4.\nThe bean and rice bowl has beans, rice, and lettuce, and costs $6.\nV means the dish has no meat.\nThe apple-oat cup has apple pieces and oats, and costs $3.\nCheese toast has bread and cheese, and costs $5.\nOrders are taken at the front desk.","questions":[{"questionText":"Which item has tomato pieces and rice?","knowledgePoint":"menu-item-details","difficulty":"A2","options":[{"text":"The tomato soup cup","isCorrect":true},{"text":"The cheese toast","isCorrect":false},{"text":"The apple-oat cup","isCorrect":false},{"text":"The bean and rice bowl","isCorrect":false}],"correctAnswer":"The tomato soup cup","evidenceExcerpt":"The tomato soup cup has tomato pieces and rice, and costs $4.","explanation":"The tomato soup cup has tomato pieces and rice, and costs $4. This line names the tomato soup cup."},{"questionText":"How much does the bean and rice bowl cost?","knowledgePoint":"menu-price","difficulty":"A2","options":[{"text":"$3","isCorrect":false},{"text":"$6","isCorrect":true},{"text":"$4","isCorrect":false},{"text":"$5","isCorrect":false}],"correctAnswer":"$6","evidenceExcerpt":"The bean and rice bowl has beans, rice, and lettuce, and costs $6.","explanation":"The bean and rice bowl has beans, rice, and lettuce, and costs $6. The listed price is $6."},{"questionText":"Which costs less, the tomato soup cup or the apple-oat cup?","knowledgePoint":"menu-price-comparison","difficulty":"A2","options":[{"text":"The tomato soup cup","isCorrect":false},{"text":"The cheese toast","isCorrect":false},{"text":"The apple-oat cup","isCorrect":true},{"text":"The bean and rice bowl","isCorrect":false}],"correctAnswer":"The apple-oat cup","evidenceExcerpt":"The tomato soup cup has tomato pieces and rice, and costs $4.\nThe bean and rice bowl has beans, rice, and lettuce, and costs $6.\nV means the dish has no meat.\nThe apple-oat cup has apple pieces and oats, and costs $3.","explanation":"The tomato soup cup has tomato pieces and rice, and costs $4.\nThe bean and rice bowl has beans, rice, and lettuce, and costs $6.\nV means the dish has no meat.\nThe apple-oat cup has apple pieces and oats, and costs $3. The apple-oat cup costs less."},{"questionText":"What does the V mark mean?","knowledgePoint":"menu-mark","difficulty":"A2","options":[{"text":"The dish has cheese","isCorrect":false},{"text":"The dish costs less","isCorrect":false},{"text":"The dish has rice","isCorrect":false},{"text":"The dish has no meat","isCorrect":true}],"correctAnswer":"The dish has no meat","evidenceExcerpt":"V means the dish has no meat.","explanation":"V means the dish has no meat. The menu explains the mark directly."},{"questionText":"Where does the cafe take orders?","knowledgePoint":"menu-location","difficulty":"A2","options":[{"text":"At the front desk","isCorrect":true},{"text":"By the window","isCorrect":false},{"text":"At the back door","isCorrect":false},{"text":"Near the music area","isCorrect":false}],"correctAnswer":"At the front desk","evidenceExcerpt":"Orders are taken at the front desk.","explanation":"Orders are taken at the front desk. This gives the place for ordering."},{"questionText":"Which ingredients are in the bean and rice bowl?","knowledgePoint":"menu-ingredients","difficulty":"A2","options":[{"text":"Tomato, bread, and cheese","isCorrect":false},{"text":"Beans, rice, and lettuce","isCorrect":true},{"text":"Apple pieces and oats","isCorrect":false},{"text":"Bread and tomato pieces","isCorrect":false}],"correctAnswer":"Beans, rice, and lettuce","evidenceExcerpt":"The bean and rice bowl has beans, rice, and lettuce, and costs $6.","explanation":"The bean and rice bowl has beans, rice, and lettuce, and costs $6. These are the listed ingredients."},{"questionText":"Which item contains cheese?","knowledgePoint":"menu-item-details","difficulty":"A2","options":[{"text":"The apple-oat cup","isCorrect":false},{"text":"The tomato soup cup","isCorrect":false},{"text":"The cheese toast","isCorrect":true},{"text":"The bean and rice bowl","isCorrect":false}],"correctAnswer":"The cheese toast","evidenceExcerpt":"Cheese toast has bread and cheese, and costs $5.","explanation":"Cheese toast has bread and cheese, and costs $5. The item name and description identify it."},{"questionText":"How many simple items does the cafe serve today?","knowledgePoint":"menu-count","difficulty":"A2","options":[{"text":"Three","isCorrect":false},{"text":"Five","isCorrect":false},{"text":"Six","isCorrect":false},{"text":"Four","isCorrect":true}],"correctAnswer":"Four","evidenceExcerpt":"Today the cafe serves four simple items.","explanation":"Today the cafe serves four simple items. The number in the sentence is four."},{"questionText":"What kind of place uses this menu?","knowledgePoint":"text-purpose","difficulty":"A2","options":[{"text":"A cafe","isCorrect":true},{"text":"A library","isCorrect":false},{"text":"A bus station","isCorrect":false},{"text":"A classroom","isCorrect":false}],"correctAnswer":"A cafe","evidenceExcerpt":"Fictional practice cafe menu - Maple Corner Cafe.","explanation":"Fictional practice cafe menu - Maple Corner Cafe. The heading identifies a cafe menu."},{"questionText":"What fruit is in the apple-oat cup?","knowledgePoint":"menu-ingredients","difficulty":"A2","options":[{"text":"Pear","isCorrect":false},{"text":"Apple","isCorrect":true},{"text":"Orange","isCorrect":false},{"text":"Banana","isCorrect":false}],"correctAnswer":"Apple","evidenceExcerpt":"The apple-oat cup has apple pieces and oats, and costs $3.","explanation":"The apple-oat cup has apple pieces and oats, and costs $3. Apple pieces are named in the description."}]},{"lessonId":"simple-recipe-card","title":"A Simple Recipe Card","situation":"simple-recipe-card","readingText":"Fictional practice recipe card - Yogurt and Fruit Cup.\nThis card makes one small cup.\nIngredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats.\nStep 1: Spoon the yogurt into a bowl.\nStep 2: Add banana and berries.\nStep 3: Add oats to the bowl.\nStep 4: Mix everything with a spoon.\nThe numbered steps show the order for making the cup.","questions":[{"questionText":"Which ingredients does the card list?","knowledgePoint":"recipe-ingredients","difficulty":"A2","options":[{"text":"Yogurt, banana, berries, and oats","isCorrect":true},{"text":"Rice, beans, and lettuce","isCorrect":false},{"text":"Tomato, bread, and cheese","isCorrect":false},{"text":"Apple, rice, and soup","isCorrect":false}],"correctAnswer":"Yogurt, banana, berries, and oats","evidenceExcerpt":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats.","explanation":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats. The card lists all four ingredients."},{"questionText":"How many bananas does the card list?","knowledgePoint":"recipe-quantity","difficulty":"A2","options":[{"text":"Two","isCorrect":false},{"text":"1 banana","isCorrect":true},{"text":"Five","isCorrect":false},{"text":"Three","isCorrect":false}],"correctAnswer":"1 banana","evidenceExcerpt":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats.","explanation":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats. The list has 1 banana."},{"questionText":"What do you spoon into the bowl first?","knowledgePoint":"recipe-sequence","difficulty":"A2","options":[{"text":"Oats","isCorrect":false},{"text":"Berries","isCorrect":false},{"text":"The yogurt","isCorrect":true},{"text":"The banana","isCorrect":false}],"correctAnswer":"The yogurt","evidenceExcerpt":"Step 1: Spoon the yogurt into a bowl.","explanation":"Step 1: Spoon the yogurt into a bowl. This is the first numbered step."},{"questionText":"What do you add after the yogurt goes into the bowl?","knowledgePoint":"recipe-sequence","difficulty":"A2","options":[{"text":"More yogurt","isCorrect":false},{"text":"Banana and berries","isCorrect":true},{"text":"Bread and cheese","isCorrect":false},{"text":"Rice and beans","isCorrect":false}],"correctAnswer":"Banana and berries","evidenceExcerpt":"Step 2: Add banana and berries.","explanation":"Step 2: Add banana and berries. It comes after Step 1, which spoons the yogurt into the bowl."},{"questionText":"What goes into the bowl after the banana and berries?","knowledgePoint":"recipe-sequence","difficulty":"A2","options":[{"text":"The oats","isCorrect":true},{"text":"The soup","isCorrect":false},{"text":"The cheese","isCorrect":false},{"text":"The lettuce","isCorrect":false}],"correctAnswer":"The oats","evidenceExcerpt":"Step 3: Add oats to the bowl.","explanation":"Step 3: Add oats to the bowl. The card places it after Step 2."},{"questionText":"What is the last step?","knowledgePoint":"recipe-sequence","difficulty":"A2","options":[{"text":"Spoon yogurt into a bowl","isCorrect":false},{"text":"Add oats to the bowl","isCorrect":false},{"text":"Add banana and berries","isCorrect":false},{"text":"Mix everything with a spoon","isCorrect":true}],"correctAnswer":"Mix everything with a spoon","evidenceExcerpt":"Step 4: Mix everything with a spoon.","explanation":"Step 4: Mix everything with a spoon. It is the last numbered step."},{"questionText":"How many berries does the card list?","knowledgePoint":"recipe-quantity","difficulty":"A2","options":[{"text":"1 berry","isCorrect":false},{"text":"2 berries","isCorrect":false},{"text":"5 berries","isCorrect":true},{"text":"3 berries","isCorrect":false}],"correctAnswer":"5 berries","evidenceExcerpt":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats.","explanation":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats. The number beside berries is 5."},{"questionText":"How many spoons of oats does the card list?","knowledgePoint":"recipe-quantity","difficulty":"A2","options":[{"text":"1 spoon","isCorrect":false},{"text":"4 spoons","isCorrect":false},{"text":"5 spoons","isCorrect":false},{"text":"2 spoons","isCorrect":true}],"correctAnswer":"2 spoons","evidenceExcerpt":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats.","explanation":"Ingredients: 1 cup of yogurt, 1 banana, 5 berries, and 2 spoons of oats. The list says 2 spoons."},{"questionText":"What do you use to mix the cup?","knowledgePoint":"recipe-tool","difficulty":"A2","options":[{"text":"A spoon","isCorrect":true},{"text":"A plate","isCorrect":false},{"text":"A cup","isCorrect":false},{"text":"A fork","isCorrect":false}],"correctAnswer":"A spoon","evidenceExcerpt":"Step 4: Mix everything with a spoon.","explanation":"Step 4: Mix everything with a spoon. The card names a spoon for mixing."},{"questionText":"How much does this recipe card make?","knowledgePoint":"recipe-amount","difficulty":"A2","options":[{"text":"One small cup","isCorrect":true},{"text":"Two bowls","isCorrect":false},{"text":"Five cups","isCorrect":false},{"text":"One large plate","isCorrect":false}],"correctAnswer":"One small cup","evidenceExcerpt":"This card makes one small cup.","explanation":"This card makes one small cup. It tells how much the recipe makes."}]},{"lessonId":"food-fair-information-sheet","title":"A Food Fair Information Sheet","situation":"food-fair-information-sheet","readingText":"Fictional practice food fair sheet - Riverside Food Fair.\nThe fair is on Saturday at Maple Hall.\nIt opens at 10:00 and closes at 15:00.\nThe soup stall is open from 10:00 to 13:00, and its menu has tomato soup.\nThe fruit cup stall opens at 11:00 and closes at 15:00.\nThe bread stall is open from 12:00 to 15:00.\nMusic begins at 13:00 beside the main table.\nVisitors can read stall menus at each table.","questions":[{"questionText":"What day is the food fair?","knowledgePoint":"fair-day","difficulty":"A2","options":[{"text":"Saturday","isCorrect":true},{"text":"Monday","isCorrect":false},{"text":"Thursday","isCorrect":false},{"text":"Sunday","isCorrect":false}],"correctAnswer":"Saturday","evidenceExcerpt":"The fair is on Saturday at Maple Hall.","explanation":"The fair is on Saturday at Maple Hall. The day is Saturday."},{"questionText":"Where is the fair?","knowledgePoint":"fair-location","difficulty":"A2","options":[{"text":"Riverside Park","isCorrect":false},{"text":"Maple Hall","isCorrect":true},{"text":"The library","isCorrect":false},{"text":"The train station","isCorrect":false}],"correctAnswer":"Maple Hall","evidenceExcerpt":"The fair is on Saturday at Maple Hall.","explanation":"The fair is on Saturday at Maple Hall. Maple Hall is the event place."},{"questionText":"What time does the fair open?","knowledgePoint":"fair-opening-time","difficulty":"A2","options":[{"text":"11:00","isCorrect":false},{"text":"12:00","isCorrect":false},{"text":"10:00","isCorrect":true},{"text":"15:00","isCorrect":false}],"correctAnswer":"10:00","evidenceExcerpt":"It opens at 10:00 and closes at 15:00.","explanation":"It opens at 10:00 and closes at 15:00. The opening time is 10:00."},{"questionText":"What time does the fair close?","knowledgePoint":"fair-closing-time","difficulty":"A2","options":[{"text":"13:00","isCorrect":false},{"text":"14:00","isCorrect":false},{"text":"10:00","isCorrect":false},{"text":"15:00","isCorrect":true}],"correctAnswer":"15:00","evidenceExcerpt":"It opens at 10:00 and closes at 15:00.","explanation":"It opens at 10:00 and closes at 15:00. The closing time is 15:00."},{"questionText":"Which stall has tomato soup on its menu?","knowledgePoint":"fair-stall-details","difficulty":"A2","options":[{"text":"The soup stall","isCorrect":true},{"text":"The fruit cup stall","isCorrect":false},{"text":"The bread stall","isCorrect":false},{"text":"The music stall","isCorrect":false}],"correctAnswer":"The soup stall","evidenceExcerpt":"The soup stall is open from 10:00 to 13:00, and its menu has tomato soup.","explanation":"The soup stall is open from 10:00 to 13:00, and its menu has tomato soup. The soup is listed for that stall."},{"questionText":"What time does the fruit cup stall open?","knowledgePoint":"fair-stall-time","difficulty":"A2","options":[{"text":"10:00","isCorrect":false},{"text":"11:00","isCorrect":true},{"text":"12:00","isCorrect":false},{"text":"13:00","isCorrect":false}],"correctAnswer":"11:00","evidenceExcerpt":"The fruit cup stall opens at 11:00 and closes at 15:00.","explanation":"The fruit cup stall opens at 11:00 and closes at 15:00. Its opening time is 11:00."},{"questionText":"Which stall is open from 12:00?","knowledgePoint":"fair-stall-details","difficulty":"A2","options":[{"text":"The soup stall","isCorrect":false},{"text":"The fruit cup stall","isCorrect":false},{"text":"The bread stall","isCorrect":true},{"text":"The music stall","isCorrect":false}],"correctAnswer":"The bread stall","evidenceExcerpt":"The bread stall is open from 12:00 to 15:00.","explanation":"The bread stall is open from 12:00 to 15:00. This is the stall with that start time."},{"questionText":"When does the music begin?","knowledgePoint":"fair-event-time","difficulty":"A2","options":[{"text":"13:00","isCorrect":true},{"text":"10:00","isCorrect":false},{"text":"11:00","isCorrect":false},{"text":"15:00","isCorrect":false}],"correctAnswer":"13:00","evidenceExcerpt":"Music begins at 13:00 beside the main table.","explanation":"Music begins at 13:00 beside the main table. The event starts at 13:00."},{"questionText":"Where does the music begin?","knowledgePoint":"fair-event-location","difficulty":"A2","options":[{"text":"At the front desk","isCorrect":false},{"text":"Beside the main table","isCorrect":true},{"text":"At Maple Hall's door","isCorrect":false},{"text":"Near the bread stall","isCorrect":false}],"correctAnswer":"Beside the main table","evidenceExcerpt":"Music begins at 13:00 beside the main table.","explanation":"Music begins at 13:00 beside the main table. The location is beside the main table."},{"questionText":"What can visitors read at each table?","knowledgePoint":"fair-information","difficulty":"A2","options":[{"text":"Stall menus","isCorrect":true},{"text":"Bus tickets","isCorrect":false},{"text":"Class lists","isCorrect":false},{"text":"Room numbers","isCorrect":false}],"correctAnswer":"Stall menus","evidenceExcerpt":"Visitors can read stall menus at each table.","explanation":"Visitors can read stall menus at each table. The information sheet says what is available to read."}]},{"lessonId":"lunch-message-dietary-preferences","title":"A Lunch Message with Dietary Preferences","situation":"lunch-message-dietary-preferences","readingText":"Fictional practice lunch message.\nMia: I prefer lunch without meat. I like rice and beans, and I do not want cheese today.\nLeo: I can bring a rice and bean bowl without cheese. Is that okay?\nMia: Yes, that is good. Please add lettuce.\nLeo: I will bring it at 12:15 to the library table.\nMia: Great. I will meet you there.","questions":[{"questionText":"What kind of lunch does Mia prefer?","knowledgePoint":"dietary-preference","difficulty":"A2","options":[{"text":"Without meat","isCorrect":true},{"text":"With cheese","isCorrect":false},{"text":"With tomato soup","isCorrect":false},{"text":"Without rice","isCorrect":false}],"correctAnswer":"Without meat","evidenceExcerpt":"Mia: I prefer lunch without meat.","explanation":"Mia: I prefer lunch without meat. This is her stated preference."},{"questionText":"Which two foods does Mia say she likes?","knowledgePoint":"dietary-preference","difficulty":"A2","options":[{"text":"Bread and cheese","isCorrect":false},{"text":"Rice and beans","isCorrect":true},{"text":"Oats and berries","isCorrect":false},{"text":"Soup and toast","isCorrect":false}],"correctAnswer":"Rice and beans","evidenceExcerpt":"I like rice and beans, and I do not want cheese today.","explanation":"I like rice and beans, and I do not want cheese today. Mia names rice and beans."},{"questionText":"What does Mia not want today?","knowledgePoint":"dietary-preference","difficulty":"A2","options":[{"text":"Lettuce","isCorrect":false},{"text":"Rice","isCorrect":false},{"text":"Cheese","isCorrect":true},{"text":"Beans","isCorrect":false}],"correctAnswer":"Cheese","evidenceExcerpt":"I like rice and beans, and I do not want cheese today.","explanation":"I like rice and beans, and I do not want cheese today. Mia says she does not want cheese."},{"questionText":"What can Leo bring for lunch?","knowledgePoint":"dietary-response","difficulty":"A2","options":[{"text":"A rice and bean bowl without cheese","isCorrect":true},{"text":"A cheese toast with soup","isCorrect":false},{"text":"An apple-oat cup","isCorrect":false},{"text":"A tomato and bread plate","isCorrect":false}],"correctAnswer":"A rice and bean bowl without cheese","evidenceExcerpt":"Leo: I can bring a rice and bean bowl without cheese. Is that okay?","explanation":"Leo: I can bring a rice and bean bowl without cheese. Is that okay? He offers that meal."},{"questionText":"Does Mia agree with Leo's meal idea?","knowledgePoint":"dietary-confirmation","difficulty":"A2","options":[{"text":"No, that is not good","isCorrect":false},{"text":"Yes, that is good","isCorrect":true},{"text":"She does not answer","isCorrect":false},{"text":"She asks for toast","isCorrect":false}],"correctAnswer":"Yes, that is good","evidenceExcerpt":"Mia: Yes, that is good. Please add lettuce.","explanation":"Mia: Yes, that is good. Please add lettuce. She agrees with the meal idea."},{"questionText":"What does Mia ask Leo to add?","knowledgePoint":"dietary-request","difficulty":"A2","options":[{"text":"Cheese","isCorrect":false},{"text":"Tomato","isCorrect":false},{"text":"Oats","isCorrect":false},{"text":"Lettuce","isCorrect":true}],"correctAnswer":"Lettuce","evidenceExcerpt":"Mia: Yes, that is good. Please add lettuce.","explanation":"Mia: Yes, that is good. Please add lettuce. She asks for lettuce."},{"questionText":"What time will Leo bring lunch?","knowledgePoint":"message-time","difficulty":"A2","options":[{"text":"12:15","isCorrect":true},{"text":"10:00","isCorrect":false},{"text":"13:00","isCorrect":false},{"text":"15:00","isCorrect":false}],"correctAnswer":"12:15","evidenceExcerpt":"Leo: I will bring it at 12:15 to the library table.","explanation":"Leo: I will bring it at 12:15 to the library table. The time is 12:15."},{"questionText":"Where will Leo bring the lunch?","knowledgePoint":"message-location","difficulty":"A2","options":[{"text":"The front desk","isCorrect":false},{"text":"Maple Hall","isCorrect":false},{"text":"The library table","isCorrect":true},{"text":"The main table","isCorrect":false}],"correctAnswer":"The library table","evidenceExcerpt":"Leo: I will bring it at 12:15 to the library table.","explanation":"Leo: I will bring it at 12:15 to the library table. The place is the library table."},{"questionText":"Who says he can bring the meal?","knowledgePoint":"message-speaker","difficulty":"A2","options":[{"text":"Mia","isCorrect":false},{"text":"Leo","isCorrect":true},{"text":"A cafe worker","isCorrect":false},{"text":"A teacher","isCorrect":false}],"correctAnswer":"Leo","evidenceExcerpt":"Leo: I can bring a rice and bean bowl without cheese. Is that okay?","explanation":"Leo: I can bring a rice and bean bowl without cheese. Is that okay? Leo offers to bring the meal."},{"questionText":"What does Mia say after Leo gives the time and place?","knowledgePoint":"message-response","difficulty":"A2","options":[{"text":"She will meet him there","isCorrect":true},{"text":"She will go to Maple Hall","isCorrect":false},{"text":"She wants a different meal","isCorrect":false},{"text":"She will bring the soup","isCorrect":false}],"correctAnswer":"She will meet him there","evidenceExcerpt":"Mia: Great. I will meet you there.","explanation":"Mia: Great. I will meet you there. She says she will meet Leo at the place he named."}]}]}$learne_a2_reading_topic_six_payload_98b41ce72765$::jsonb;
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
    IF v_source_topic_count <> 5 THEN
        RAISE EXCEPTION 'Topics 1 to 5 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans'),
                (5,'Shopping and Product Information')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 5 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 5 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 5 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans'),
            (5,'Shopping and Product Information')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index
      AND tr.description IS NOT DISTINCT FROM t.description;
    IF v_topic_match_count <> 5 THEN
        RAISE EXCEPTION 'Topics 1 to 5 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_six_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=6;
    IF v_topic_six_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=6
    ) THEN
        RAISE EXCEPTION 'Topic six must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 7 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 7 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 6 THEN
        RAISE EXCEPTION 'Only topic order 6 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,6)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,6)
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
END $a2_reading_topic_six$;
COMMIT;
