ALTER TABLE review_schedules ADD CONSTRAINT old_global_subject UNIQUE (subject_key);
INSERT INTO study_entries (id, study_date, subject, subject_key, description, duration_minutes, session_count)
    VALUES ('unowned-study', CURRENT_DATE, 'Órfão', 'órfão', '', 25, 1);
INSERT INTO scheduled_studies (id, study_date, subject, session_count, study_minutes, break_minutes)
    VALUES ('unowned-scheduled', CURRENT_DATE, 'Órfão', 1, 25, 5);
INSERT INTO review_schedules (id, subject, subject_key, due_date, interval_index)
    VALUES ('unowned-review', 'Órfão', 'órfão', CURRENT_DATE, 0);
