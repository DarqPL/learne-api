BEGIN;
DO $order_fix$
BEGIN
    IF (SELECT count(*) FROM lessons l JOIN topics t ON t.id=l.topic_id
        WHERE t.course_id=240 AND t.order_index=2
          AND l.title IN ('A platform change','Checking the bus timetable','Buying a ticket for a day trip','A delayed journey')
          AND l.order_index=1) <> 4 THEN
        RAISE EXCEPTION 'expected four target lessons at order 1';
    END IF;
    IF (SELECT count(*) FROM lesson_revisions lr JOIN topic_revisions tr ON tr.id=lr.topic_revision_id
        WHERE tr.revision_id=41 AND tr.order_index=2
          AND lr.title IN ('A platform change','Checking the bus timetable','Buying a ticket for a day trip','A delayed journey')
          AND lr.order_index=1) <> 4 THEN
        RAISE EXCEPTION 'expected four target snapshots at order 1';
    END IF;
END $order_fix$;
ROLLBACK;
