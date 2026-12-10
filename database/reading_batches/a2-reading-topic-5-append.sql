-- Review-only append for Shopping and Product Information topic 5; apply only after explicit approval.
-- Target course_id=241, revision_id=43
BEGIN;
DO $a2_reading_topic_five$
DECLARE
    v_course_id BIGINT := 241;
    v_revision_id BIGINT := 43;
    v_teacher_id BIGINT;
    v_teacher_count INTEGER;
    v_source_topic_count INTEGER;
    v_revision_topic_count INTEGER;
    v_topic_match_count INTEGER;
    v_topic_five_count INTEGER;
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
    v_payload JSONB := $learne_a2_reading_topic_five_payload_bc12aa11dc9a${"course":{"name":"A2 Reading: Everyday English","teacherEmail":"doan.thu.trang@learne.local","skill":"READING","level":"A2"},"topicId":"shopping-product-information","topicName":"Shopping and Product Information","topicOrder":5,"lessons":[{"lessonId":"product-label","title":"A Product Label","situation":"product-label","readingText":"Fictional practice product label - Sunny Grove Apple Juice.\nContents: apple juice and water.\nBottle size: 250 ml.\nServings per bottle: 2.\nBefore opening, keep the bottle in a cool, dry cupboard.\nAfter opening, keep it in the fridge and use it within 2 days.\nPour into a clean glass.\nThis label is invented for A2 reading practice, not for a real drink.","questions":[{"questionText":"What fruit is named in the contents?","knowledgePoint":"product-ingredient","difficulty":"A2","options":[{"text":"Apple","isCorrect":true},{"text":"Orange","isCorrect":false},{"text":"Pear","isCorrect":false},{"text":"Peach","isCorrect":false}],"correctAnswer":"Apple","evidenceExcerpt":"Contents: apple juice and water.","explanation":"Contents: apple juice and water. The contents list apple juice, so apple is named."},{"questionText":"What is mixed with the apple juice?","knowledgePoint":"product-ingredient","difficulty":"A2","options":[{"text":"Milk","isCorrect":false},{"text":"Water","isCorrect":true},{"text":"Tea","isCorrect":false},{"text":"Lemon","isCorrect":false}],"correctAnswer":"Water","evidenceExcerpt":"Contents: apple juice and water.","explanation":"Contents: apple juice and water. The contents list water with the apple juice."},{"questionText":"How much juice is in the bottle?","knowledgePoint":"product-volume","difficulty":"A2","options":[{"text":"200 ml","isCorrect":false},{"text":"500 ml","isCorrect":false},{"text":"250 ml","isCorrect":true},{"text":"150 ml","isCorrect":false}],"correctAnswer":"250 ml","evidenceExcerpt":"Bottle size: 250 ml.","explanation":"Bottle size: 250 ml. The label gives the bottle size as 250 ml."},{"questionText":"How many servings are in one bottle?","knowledgePoint":"product-servings","difficulty":"A2","options":[{"text":"1 serving","isCorrect":false},{"text":"3 servings","isCorrect":false},{"text":"4 servings","isCorrect":false},{"text":"2 servings","isCorrect":true}],"correctAnswer":"2 servings","evidenceExcerpt":"Servings per bottle: 2.","explanation":"Servings per bottle: 2. The label lists 2 servings per bottle."},{"questionText":"Where should the unopened bottle be kept?","knowledgePoint":"storage-before-opening","difficulty":"A2","options":[{"text":"In a cool, dry cupboard","isCorrect":true},{"text":"Beside a sunny window","isCorrect":false},{"text":"In a warm oven","isCorrect":false},{"text":"Under running water","isCorrect":false}],"correctAnswer":"In a cool, dry cupboard","evidenceExcerpt":"Before opening, keep the bottle in a cool, dry cupboard.","explanation":"Before opening, keep the bottle in a cool, dry cupboard. Before opening, the label says to keep it in a cool, dry cupboard."},{"questionText":"Where should the bottle be kept after opening?","knowledgePoint":"storage-after-opening","difficulty":"A2","options":[{"text":"On a desk","isCorrect":false},{"text":"In the fridge","isCorrect":true},{"text":"In a cupboard","isCorrect":false},{"text":"By the front door","isCorrect":false}],"correctAnswer":"In the fridge","evidenceExcerpt":"After opening, keep it in the fridge and use it within 2 days.","explanation":"After opening, keep it in the fridge and use it within 2 days. The after-opening instruction says to keep it in the fridge."},{"questionText":"How soon should the opened juice be used?","knowledgePoint":"use-time","difficulty":"A2","options":[{"text":"Within 1 day","isCorrect":false},{"text":"Within 5 days","isCorrect":false},{"text":"Within 2 days","isCorrect":true},{"text":"Within 7 days","isCorrect":false}],"correctAnswer":"Within 2 days","evidenceExcerpt":"After opening, keep it in the fridge and use it within 2 days.","explanation":"After opening, keep it in the fridge and use it within 2 days. The label says to use the opened juice within 2 days."},{"questionText":"What should a customer pour the drink into?","knowledgePoint":"product-use","difficulty":"A2","options":[{"text":"A paper bag","isCorrect":false},{"text":"A clean glass","isCorrect":true},{"text":"A cooking pot","isCorrect":false},{"text":"A lunch box","isCorrect":false}],"correctAnswer":"A clean glass","evidenceExcerpt":"Pour into a clean glass.","explanation":"Pour into a clean glass. The label tells the customer to pour it into a clean glass."},{"questionText":"Is this label for a real drink?","knowledgePoint":"fictional-source","difficulty":"A2","options":[{"text":"Yes, it is a real product","isCorrect":false},{"text":"It is a shop receipt","isCorrect":false},{"text":"It is a delivery note","isCorrect":false},{"text":"It is invented for practice","isCorrect":true}],"correctAnswer":"It is invented for practice","evidenceExcerpt":"This label is invented for A2 reading practice, not for a real drink.","explanation":"This label is invented for A2 reading practice, not for a real drink. The label says it is invented for A2 reading practice."},{"questionText":"Which two actions are listed after opening?","knowledgePoint":"after-opening-instructions","difficulty":"A2","options":[{"text":"Freeze it and use it in 7 days","isCorrect":false},{"text":"Keep it in the fridge and use it within 2 days","isCorrect":true},{"text":"Leave it outside and use it in 5 days","isCorrect":false},{"text":"Keep it in a cupboard and use it in 1 day","isCorrect":false}],"correctAnswer":"Keep it in the fridge and use it within 2 days","evidenceExcerpt":"After opening, keep it in the fridge and use it within 2 days.","explanation":"After opening, keep it in the fridge and use it within 2 days. The label gives both actions: keep it in the fridge and use it within 2 days."}]},{"lessonId":"small-shop-price-list","title":"A Small Shop Price List","situation":"small-shop-price-list","readingText":"Fictional practice price list - Cedar Lane Mini Shop.\nApple juice | 250 ml | $2\nOat biscuits | 200 g | $3\nRed mug | 300 ml | $4\nBlue mug | 300 ml | $5\nFriday offer: Buy 2 blue mugs for $8 total.\nThe offer is only for blue mugs on Friday; it does not include red mugs.\nAll prices are in dollars. This list has no delivery service.","questions":[{"questionText":"Which item is sold in a 250 ml size?","knowledgePoint":"item-size","difficulty":"A2","options":[{"text":"Red mug","isCorrect":false},{"text":"Apple juice","isCorrect":true},{"text":"Oat biscuits","isCorrect":false},{"text":"Blue mug","isCorrect":false}],"correctAnswer":"Apple juice","evidenceExcerpt":"Apple juice | 250 ml | $2","explanation":"Apple juice | 250 ml | $2 The price list shows apple juice in a 250 ml size."},{"questionText":"How much do the oat biscuits cost?","knowledgePoint":"item-price","difficulty":"A2","options":[{"text":"$2","isCorrect":false},{"text":"$5","isCorrect":false},{"text":"$3","isCorrect":true},{"text":"$4","isCorrect":false}],"correctAnswer":"$3","evidenceExcerpt":"Oat biscuits | 200 g | $3","explanation":"Oat biscuits | 200 g | $3 The listed price for oat biscuits is $3."},{"questionText":"Which mug costs less?","knowledgePoint":"price-comparison","difficulty":"A2","options":[{"text":"The blue mug","isCorrect":false},{"text":"Both mugs cost the same","isCorrect":false},{"text":"The red mug","isCorrect":true},{"text":"The apple juice","isCorrect":false}],"correctAnswer":"The red mug","evidenceExcerpt":"Red mug | 300 ml | $4\nBlue mug | 300 ml | $5","explanation":"Red mug | 300 ml | $4\nBlue mug | 300 ml | $5 The red mug is $4 and the blue mug is $5, so the red mug costs less."},{"questionText":"What must a customer buy to use the offer?","knowledgePoint":"offer-condition","difficulty":"A2","options":[{"text":"2 red mugs on Saturday","isCorrect":false},{"text":"1 blue mug on Friday","isCorrect":false},{"text":"2 blue mugs on Friday","isCorrect":true},{"text":"3 blue mugs on Monday","isCorrect":false}],"correctAnswer":"2 blue mugs on Friday","evidenceExcerpt":"Friday offer: Buy 2 blue mugs for $8 total.\nThe offer is only for blue mugs on Friday; it does not include red mugs.","explanation":"Friday offer: Buy 2 blue mugs for $8 total.\nThe offer is only for blue mugs on Friday; it does not include red mugs. The offer is for 2 blue mugs on Friday, and it costs $8 total."},{"questionText":"What is the total price for the offer?","knowledgePoint":"offer-price","difficulty":"A2","options":[{"text":"$5","isCorrect":false},{"text":"$8","isCorrect":true},{"text":"$4","isCorrect":false},{"text":"$2","isCorrect":false}],"correctAnswer":"$8","evidenceExcerpt":"Friday offer: Buy 2 blue mugs for $8 total.","explanation":"Friday offer: Buy 2 blue mugs for $8 total. The offer line gives a total price of $8."},{"questionText":"On which day is the offer available?","knowledgePoint":"offer-day","difficulty":"A2","options":[{"text":"Friday","isCorrect":true},{"text":"Monday","isCorrect":false},{"text":"Wednesday","isCorrect":false},{"text":"Sunday","isCorrect":false}],"correctAnswer":"Friday","evidenceExcerpt":"Friday offer: Buy 2 blue mugs for $8 total.","explanation":"Friday offer: Buy 2 blue mugs for $8 total. The offer line starts with Friday."},{"questionText":"Which mugs are included in the offer?","knowledgePoint":"offer-item","difficulty":"A2","options":[{"text":"Red mugs","isCorrect":false},{"text":"All mugs","isCorrect":false},{"text":"Blue mugs","isCorrect":true},{"text":"No mugs","isCorrect":false}],"correctAnswer":"Blue mugs","evidenceExcerpt":"The offer is only for blue mugs on Friday; it does not include red mugs.","explanation":"The offer is only for blue mugs on Friday; it does not include red mugs. The condition says the offer is only for blue mugs."},{"questionText":"Which mugs are not included in the offer?","knowledgePoint":"offer-exclusion","difficulty":"A2","options":[{"text":"Blue mugs","isCorrect":false},{"text":"Red mugs","isCorrect":true},{"text":"Both mug colors","isCorrect":false},{"text":"Apple juice","isCorrect":false}],"correctAnswer":"Red mugs","evidenceExcerpt":"The offer is only for blue mugs on Friday; it does not include red mugs.","explanation":"The offer is only for blue mugs on Friday; it does not include red mugs. The line says the offer does not include red mugs."},{"questionText":"What currency does the list use?","knowledgePoint":"price-currency","difficulty":"A2","options":[{"text":"Dollars","isCorrect":true},{"text":"Pounds","isCorrect":false},{"text":"Euros","isCorrect":false},{"text":"Yen","isCorrect":false}],"correctAnswer":"Dollars","evidenceExcerpt":"All prices are in dollars.","explanation":"All prices are in dollars. The price list says all prices are in dollars."},{"questionText":"Does this price list offer delivery?","knowledgePoint":"shop-service","difficulty":"A2","options":[{"text":"Delivery is available on Friday","isCorrect":false},{"text":"Delivery is free","isCorrect":false},{"text":"Delivery costs $2","isCorrect":false},{"text":"This list has no delivery service","isCorrect":true}],"correctAnswer":"This list has no delivery service","evidenceExcerpt":"This list has no delivery service.","explanation":"This list has no delivery service. The last line says the list has no delivery service."}]},{"lessonId":"online-product-description","title":"An Online Product Description","situation":"online-product-description","readingText":"Fictional practice online listing - Pine Desk Lamp.\nThe lamp has a white shade and 3 brightness settings.\nIts cable is 1.5 m long.\nThe lamp is 24 cm high, and its base is 10 cm wide.\nDelivery takes 2 days to addresses in Pine Town.\nDelivery is available only to Pine Town addresses and costs $4 per order.\nThe lamp is for indoor use only, and the bulb is not included.\nIt comes in white or green.","questions":[{"questionText":"What color is the lamp shade?","knowledgePoint":"product-feature","difficulty":"A2","options":[{"text":"White","isCorrect":true},{"text":"Blue","isCorrect":false},{"text":"Black","isCorrect":false},{"text":"Red","isCorrect":false}],"correctAnswer":"White","evidenceExcerpt":"The lamp has a white shade and 3 brightness settings.","explanation":"The lamp has a white shade and 3 brightness settings. The description says the shade is white."},{"questionText":"How many brightness settings does the lamp have?","knowledgePoint":"product-feature-count","difficulty":"A2","options":[{"text":"2","isCorrect":false},{"text":"4","isCorrect":false},{"text":"3","isCorrect":true},{"text":"5","isCorrect":false}],"correctAnswer":"3","evidenceExcerpt":"The lamp has a white shade and 3 brightness settings.","explanation":"The lamp has a white shade and 3 brightness settings. The description lists 3 brightness settings."},{"questionText":"How long is the lamp cable?","knowledgePoint":"product-dimension","difficulty":"A2","options":[{"text":"1 m","isCorrect":false},{"text":"1.5 m","isCorrect":true},{"text":"2 m","isCorrect":false},{"text":"2.5 m","isCorrect":false}],"correctAnswer":"1.5 m","evidenceExcerpt":"Its cable is 1.5 m long.","explanation":"Its cable is 1.5 m long. The listing gives the cable length as 1.5 m."},{"questionText":"How high is the lamp?","knowledgePoint":"product-dimension","difficulty":"A2","options":[{"text":"20 cm","isCorrect":false},{"text":"10 cm","isCorrect":false},{"text":"24 cm","isCorrect":true},{"text":"30 cm","isCorrect":false}],"correctAnswer":"24 cm","evidenceExcerpt":"The lamp is 24 cm high, and its base is 10 cm wide.","explanation":"The lamp is 24 cm high, and its base is 10 cm wide. The description gives the lamp height as 24 cm."},{"questionText":"How wide is the lamp base?","knowledgePoint":"product-dimension","difficulty":"A2","options":[{"text":"8 cm","isCorrect":false},{"text":"10 cm","isCorrect":true},{"text":"24 cm","isCorrect":false},{"text":"12 cm","isCorrect":false}],"correctAnswer":"10 cm","evidenceExcerpt":"The lamp is 24 cm high, and its base is 10 cm wide.","explanation":"The lamp is 24 cm high, and its base is 10 cm wide. The base width is listed as 10 cm."},{"questionText":"How long does delivery take?","knowledgePoint":"delivery-time","difficulty":"A2","options":[{"text":"1 day","isCorrect":false},{"text":"2 days","isCorrect":true},{"text":"4 days","isCorrect":false},{"text":"7 days","isCorrect":false}],"correctAnswer":"2 days","evidenceExcerpt":"Delivery takes 2 days to addresses in Pine Town.","explanation":"Delivery takes 2 days to addresses in Pine Town. The delivery detail says it takes 2 days."},{"questionText":"What is the delivery fee per order?","knowledgePoint":"delivery-fee","difficulty":"A2","options":[{"text":"$3","isCorrect":false},{"text":"$5","isCorrect":false},{"text":"$4","isCorrect":true},{"text":"$2","isCorrect":false}],"correctAnswer":"$4","evidenceExcerpt":"Delivery is available only to Pine Town addresses and costs $4 per order.","explanation":"Delivery is available only to Pine Town addresses and costs $4 per order. The listing gives a delivery cost of $4 per order."},{"questionText":"Where is delivery available?","knowledgePoint":"delivery-area","difficulty":"A2","options":[{"text":"Only to Pine Town addresses","isCorrect":true},{"text":"Only to Cedar Lane","isCorrect":false},{"text":"Only to the shop","isCorrect":false},{"text":"To every town","isCorrect":false}],"correctAnswer":"Only to Pine Town addresses","evidenceExcerpt":"Delivery is available only to Pine Town addresses and costs $4 per order.","explanation":"Delivery is available only to Pine Town addresses and costs $4 per order. The delivery area is limited to Pine Town addresses."},{"questionText":"What is not included with the lamp?","knowledgePoint":"product-limitation","difficulty":"A2","options":[{"text":"The shade","isCorrect":false},{"text":"The cable","isCorrect":false},{"text":"The bulb","isCorrect":true},{"text":"The base","isCorrect":false}],"correctAnswer":"The bulb","evidenceExcerpt":"The lamp is for indoor use only, and the bulb is not included.","explanation":"The lamp is for indoor use only, and the bulb is not included. The listing says the bulb is not included."},{"questionText":"Which colors can a customer choose?","knowledgePoint":"product-color-choice","difficulty":"A2","options":[{"text":"White or green","isCorrect":true},{"text":"Blue or red","isCorrect":false},{"text":"Black or white","isCorrect":false},{"text":"Yellow or grey","isCorrect":false}],"correctAnswer":"White or green","evidenceExcerpt":"It comes in white or green.","explanation":"It comes in white or green. The final line lists white and green as the color choices."}]},{"lessonId":"return-exchange-notice","title":"A Return or Exchange Notice","situation":"return-exchange-notice","readingText":"Fictional practice return and exchange notice - Willow Street Shop.\nThis notice is invented for A2 reading practice and is not a real store policy.\nFor a return, bring the receipt within 14 days of purchase.\nThe item must be unused and in its original box.\nFor an exchange, bring the receipt within 7 days.\nExchange items must also be unused and in the original box.\nAsk a shop assistant at the counter for help.","questions":[{"questionText":"Which shop is named in the notice?","knowledgePoint":"notice-location","difficulty":"A2","options":[{"text":"Willow Street Shop","isCorrect":true},{"text":"Cedar Lane Mini Shop","isCorrect":false},{"text":"Pine Town Shop","isCorrect":false},{"text":"Sunny Grove Shop","isCorrect":false}],"correctAnswer":"Willow Street Shop","evidenceExcerpt":"Fictional practice return and exchange notice - Willow Street Shop.","explanation":"Fictional practice return and exchange notice - Willow Street Shop. The notice names Willow Street Shop."},{"questionText":"How long is the return period?","knowledgePoint":"return-window","difficulty":"A2","options":[{"text":"7 days","isCorrect":false},{"text":"14 days","isCorrect":true},{"text":"10 days","isCorrect":false},{"text":"30 days","isCorrect":false}],"correctAnswer":"14 days","evidenceExcerpt":"For a return, bring the receipt within 14 days of purchase.","explanation":"For a return, bring the receipt within 14 days of purchase. The notice gives a return period of 14 days from purchase."},{"questionText":"What must a customer bring for a return?","knowledgePoint":"return-proof","difficulty":"A2","options":[{"text":"A photo","isCorrect":false},{"text":"The receipt","isCorrect":true},{"text":"A gift card","isCorrect":false},{"text":"A delivery box","isCorrect":false}],"correctAnswer":"The receipt","evidenceExcerpt":"For a return, bring the receipt within 14 days of purchase.","explanation":"For a return, bring the receipt within 14 days of purchase. The return line says to bring the receipt."},{"questionText":"What condition must a returned item meet?","knowledgePoint":"return-condition","difficulty":"A2","options":[{"text":"It must be used and open","isCorrect":false},{"text":"Unused and in its original box","isCorrect":true},{"text":"It must be a different size","isCorrect":false},{"text":"It must have a new label","isCorrect":false}],"correctAnswer":"Unused and in its original box","evidenceExcerpt":"The item must be unused and in its original box.","explanation":"The item must be unused and in its original box. The notice requires the item to be unused and in its original box."},{"questionText":"How long is the exchange period?","knowledgePoint":"exchange-window","difficulty":"A2","options":[{"text":"14 days","isCorrect":false},{"text":"5 days","isCorrect":false},{"text":"7 days","isCorrect":true},{"text":"21 days","isCorrect":false}],"correctAnswer":"7 days","evidenceExcerpt":"For an exchange, bring the receipt within 7 days.","explanation":"For an exchange, bring the receipt within 7 days. The notice gives an exchange period of 7 days."},{"questionText":"What condition must an exchange item meet?","knowledgePoint":"exchange-condition","difficulty":"A2","options":[{"text":"Unused and in the original box","isCorrect":true},{"text":"It must be used for one week","isCorrect":false},{"text":"It must be wrapped as a gift","isCorrect":false},{"text":"It must be in a new bag","isCorrect":false}],"correctAnswer":"Unused and in the original box","evidenceExcerpt":"Exchange items must also be unused and in the original box.","explanation":"Exchange items must also be unused and in the original box. The exchange line repeats the unused and original box condition."},{"questionText":"Who can customers ask for help?","knowledgePoint":"notice-help","difficulty":"A2","options":[{"text":"A delivery driver","isCorrect":false},{"text":"A shop assistant","isCorrect":true},{"text":"A product maker","isCorrect":false},{"text":"A bus driver","isCorrect":false}],"correctAnswer":"A shop assistant","evidenceExcerpt":"Ask a shop assistant at the counter for help.","explanation":"Ask a shop assistant at the counter for help. The notice says to ask a shop assistant."},{"questionText":"Is this a real store policy?","knowledgePoint":"fictional-policy","difficulty":"A2","options":[{"text":"It is a real law","isCorrect":false},{"text":"It is an invented practice notice","isCorrect":true},{"text":"It is a product label","isCorrect":false},{"text":"It is a shopping receipt","isCorrect":false}],"correctAnswer":"It is an invented practice notice","evidenceExcerpt":"This notice is invented for A2 reading practice and is not a real store policy.","explanation":"This notice is invented for A2 reading practice and is not a real store policy. The notice says it is invented for practice, not a real store policy."},{"questionText":"From which event is the 14-day period counted?","knowledgePoint":"return-start-date","difficulty":"A2","options":[{"text":"The delivery","isCorrect":false},{"text":"The purchase","isCorrect":true},{"text":"The exchange","isCorrect":false},{"text":"The shop opening","isCorrect":false}],"correctAnswer":"The purchase","evidenceExcerpt":"For a return, bring the receipt within 14 days of purchase.","explanation":"For a return, bring the receipt within 14 days of purchase. The notice counts the 14 days from the purchase."},{"questionText":"Where should customers ask for help?","knowledgePoint":"notice-help-location","difficulty":"A2","options":[{"text":"At the counter","isCorrect":true},{"text":"At the bus stop","isCorrect":false},{"text":"By the front door","isCorrect":false},{"text":"In the car park","isCorrect":false}],"correctAnswer":"At the counter","evidenceExcerpt":"Ask a shop assistant at the counter for help.","explanation":"Ask a shop assistant at the counter for help. The notice tells customers to ask at the counter."}]}]}$learne_a2_reading_topic_five_payload_bc12aa11dc9a$::jsonb;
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
    IF v_source_topic_count <> 4 THEN
        RAISE EXCEPTION 'Topics 1 to 4 must be the only existing source topics';
    END IF;
    IF EXISTS (
        WITH expected_topics(order_index,name) AS (
            VALUES
                (1,'Everyday Messages and Emails'),
                (2,'Signs and Public Notices'),
                (3,'Timetables and Schedules'),
                (4,'Invitations and Social Plans')
        )
        SELECT 1 FROM expected_topics e
        WHERE NOT EXISTS (
            SELECT 1 FROM topics t
            WHERE t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
        )
    ) THEN
        RAISE EXCEPTION 'Topic 1 to 4 source identities do not match';
    END IF;

    PERFORM 1 FROM topic_revisions tr
    WHERE tr.revision_id=v_revision_id
    ORDER BY tr.order_index
    FOR SHARE;
    SELECT count(*) INTO v_revision_topic_count
    FROM topic_revisions tr WHERE tr.revision_id=v_revision_id;
    IF v_revision_topic_count <> 4 THEN
        RAISE EXCEPTION 'The target revision must contain only Topics 1 to 4 before append';
    END IF;
    WITH expected_topics(order_index,name) AS (
        VALUES
            (1,'Everyday Messages and Emails'),
            (2,'Signs and Public Notices'),
            (3,'Timetables and Schedules'),
            (4,'Invitations and Social Plans')
    )
    SELECT count(*) INTO v_topic_match_count
    FROM expected_topics e
    JOIN topics t ON t.course_id=v_course_id AND t.order_index=e.order_index AND t.name=e.name
    JOIN topic_revisions tr ON tr.revision_id=v_revision_id AND tr.source_topic_id=t.id
      AND tr.name=t.name AND tr.order_index=t.order_index;
    IF v_topic_match_count <> 4 THEN
        RAISE EXCEPTION 'Topics 1 to 4 revision snapshots do not match their source rows';
    END IF;

    SELECT count(*) INTO v_topic_five_count
    FROM topics t WHERE t.course_id=v_course_id AND t.order_index=5;
    IF v_topic_five_count <> 0 OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index=5
    ) THEN
        RAISE EXCEPTION 'Topic five must be absent from source rows and all revision snapshots';
    END IF;
    IF EXISTS (
        SELECT 1 FROM topics t
        WHERE t.course_id=v_course_id AND t.order_index BETWEEN 6 AND 10
    ) OR EXISTS (
        SELECT 1 FROM topic_revisions tr
        JOIN course_revisions cr ON cr.id=tr.revision_id
        WHERE cr.course_id=v_course_id AND tr.order_index BETWEEN 6 AND 10
    ) THEN
        RAISE EXCEPTION 'Future topic rows or snapshots must be absent';
    END IF;
    IF (v_payload->>'topicOrder')::integer <> 5 THEN
        RAISE EXCEPTION 'Only topic order 5 can be appended by this script';
    END IF;

    INSERT INTO topics(course_id,name,description,order_index)
    VALUES(v_course_id,v_payload->>'topicName',NULL,5)
    RETURNING id INTO v_topic_id;
    INSERT INTO topic_revisions(revision_id,source_topic_id,name,description,order_index)
    VALUES(v_revision_id,v_topic_id,v_payload->>'topicName',NULL,5)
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
END $a2_reading_topic_five$;
COMMIT;
