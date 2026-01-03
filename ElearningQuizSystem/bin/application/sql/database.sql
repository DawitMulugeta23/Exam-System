-- Additional Indexes for Performance
CREATE INDEX idx_exams_instructor ON exams(instructor_id);
CREATE INDEX idx_results_student ON results(student_id);
CREATE INDEX idx_results_exam ON results(exam_id);
CREATE INDEX idx_questions_exam ON questions(exam_id);
CREATE INDEX idx_student_answers_result ON student_answers(result_id);
CREATE INDEX idx_user_sessions_user ON user_sessions(user_id);

-- Create View for Exam Statistics
CREATE VIEW exam_statistics AS
SELECT 
    e.exam_id,
    e.exam_title,
    COUNT(DISTINCT r.student_id) as total_students,
    AVG(r.percentage) as average_score,
    SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as passed_students,
    SUM(CASE WHEN r.status = 'Fail' THEN 1 ELSE 0 END) as failed_students
FROM exams e
LEFT JOIN results r ON e.exam_id = r.exam_id
WHERE r.status IN ('Pass', 'Fail')
GROUP BY e.exam_id, e.exam_title;

-- Create View for Student Performance
CREATE VIEW student_performance AS
SELECT 
    u.user_id,
    u.username,
    u.first_name,
    u.last_name,
    COUNT(r.result_id) as exams_taken,
    AVG(r.percentage) as average_percentage,
    SUM(CASE WHEN r.status = 'Pass' THEN 1 ELSE 0 END) as exams_passed
FROM users u
JOIN results r ON u.user_id = r.student_id
WHERE u.user_type = 'student'
GROUP BY u.user_id, u.username, u.first_name, u.last_name;

-- Create Trigger for Exam Date Validation
DELIMITER $$
CREATE TRIGGER validate_exam_dates
BEFORE INSERT ON exams
FOR EACH ROW
BEGIN
    IF NEW.end_date <= NEW.start_date THEN
        SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'End date must be after start date';
    END IF;
END$$
DELIMITER ;

-- Create Trigger for Result Calculation
DELIMITER $$
CREATE TRIGGER calculate_result_percentage
BEFORE UPDATE ON results
FOR EACH ROW
BEGIN
    IF NEW.score IS NOT NULL AND NEW.total_marks > 0 THEN
        SET NEW.percentage = (NEW.score / NEW.total_marks) * 100;
        
        IF NEW.percentage >= 50 THEN
            SET NEW.status = 'Pass';
        ELSE
            SET NEW.status = 'Fail';
        END IF;
    END IF;
END$$
DELIMITER ;