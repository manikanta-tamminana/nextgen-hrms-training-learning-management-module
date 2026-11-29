-- Reference values taken from the drop-down lists of the original application.
-- Existing rows are never changed.

INSERT INTO department (department_name)
SELECT v.name
FROM (VALUES
    ('Finance Department'),
    ('Agriculture'),
    ('Agriculture (Horticulture)'),
    ('Information Technology'),
    ('PWD (Public Works Department)'),
    ('Health & Family Welfare'),
    ('School Education'),
    ('Treasury Department'),
    ('Panchayats')
) AS v(name)
WHERE NOT EXISTS (SELECT 1 FROM department d WHERE LOWER(d.department_name) = LOWER(v.name));

INSERT INTO training_type (type_name)
SELECT v.name
FROM (VALUES ('Induction'), ('Refresher'), ('Specialization'), ('Technical')) AS v(name)
WHERE NOT EXISTS (SELECT 1 FROM training_type t WHERE LOWER(t.type_name) = LOWER(v.name));

INSERT INTO training_module (module_name, type_id)
SELECT v.name, t.type_id
FROM (VALUES
    ('Cyber Security Awareness', 'Refresher'),
    ('Data Privacy Compliance', 'Induction'),
    ('e-Procurement & GeM', 'Specialization'),
    ('Financial Rules & Procedures', 'Induction'),
    ('Leave & Attendance Rules', 'Induction'),
    ('RTI Act Compliance', 'Refresher'),
    ('Office Automation & e-Office', 'Technical'),
    ('Treasury Integration Systems', 'Technical')
) AS v(name, type_name)
JOIN training_type t ON LOWER(t.type_name) = LOWER(v.type_name)
WHERE NOT EXISTS (SELECT 1 FROM training_module m WHERE LOWER(m.module_name) = LOWER(v.name));
