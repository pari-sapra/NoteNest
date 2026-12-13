-- Demo data. Loaded automatically only when the database is empty.
-- (No semicolons inside text values, because the script is split on semicolons.)

INSERT INTO categories (category_id, category_name) VALUES
 (1, 'Programming'), (2, 'Databases'), (3, 'Data Structures'), (4, 'Operating Systems'), (5, 'General Study');

INSERT INTO tags (tag_id, tag_name) VALUES
 (1, 'java'), (2, 'oop'), (3, 'dbms'), (4, 'sql'), (5, 'dsa'),
 (6, 'os'), (7, 'jdbc'), (8, 'collections'), (9, 'exam'), (10, 'threads');

INSERT INTO notes (note_id, title, content, category_id, created_at, updated_at, view_count) VALUES
 (1, 'Java Inheritance',
  'Inheritance lets a subclass reuse fields and methods of a superclass using the extends keyword. Java supports single inheritance for classes. Use super to call the parent constructor.',
  1, NOW() - INTERVAL 9 DAY, NOW() - INTERVAL 2 DAY, 7),
 (2, 'Java Polymorphism',
  'Polymorphism means one interface with many forms. Compile-time polymorphism is method overloading. Runtime polymorphism is method overriding resolved by the JVM using the actual object type.',
  1, NOW() - INTERVAL 8 DAY, NOW() - INTERVAL 8 DAY, 5),
 (3, 'Java Collections Overview',
  'ArrayList is a resizable array. LinkedList is good for frequent insertion. HashSet stores unique elements. HashMap stores key-value pairs. TreeMap keeps keys sorted.',
  1, NOW() - INTERVAL 7 DAY, NOW() - INTERVAL 7 DAY, 4),
 (4, 'Multithreading Basics',
  'A thread can be created by extending Thread or implementing Runnable. Call start() not run(). Use synchronized to protect shared data. join() waits for a thread to finish.',
  1, NOW() - INTERVAL 6 DAY, NOW() - INTERVAL 6 DAY, 3),
 (5, 'JDBC Connectivity Steps',
  'Load the driver, get a Connection from DriverManager, create a PreparedStatement, execute the query and process the ResultSet. Always close resources using try-with-resources.',
  1, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY, 6),
 (6, 'DBMS Normalization',
  'Normalization removes redundancy. 1NF means atomic values. 2NF removes partial dependency. 3NF removes transitive dependency. BCNF is a stronger form of 3NF.',
  2, NOW() - INTERVAL 5 DAY, NOW() - INTERVAL 5 DAY, 8),
 (7, 'SQL Joins',
  'INNER JOIN returns matching rows. LEFT JOIN returns all rows from the left table plus matches. RIGHT JOIN is the mirror of LEFT JOIN. FULL JOIN returns all rows from both tables.',
  2, NOW() - INTERVAL 4 DAY, NOW() - INTERVAL 4 DAY, 2),
 (8, 'Binary Search Tree Notes',
  'In a BST the left child is smaller and the right child is larger than the parent. Search, insert and delete take O(h) time where h is the height of the tree.',
  3, NOW() - INTERVAL 3 DAY, NOW() - INTERVAL 3 DAY, 1),
 (9, 'Process Scheduling',
  'The CPU scheduler picks the next process from the ready queue. Common algorithms are FCFS, SJF, Round Robin and Priority scheduling.',
  4, NOW() - INTERVAL 2 DAY, NOW() - INTERVAL 2 DAY, 2),
 (10, 'Exam Revision Plan',
  'Revise Java collections and JDBC first. Then DBMS normalization and SQL joins. Finish with OS scheduling and DSA trees.',
  5, NOW() - INTERVAL 1 DAY, NOW() - INTERVAL 1 DAY, 3);

INSERT INTO note_tags (note_id, tag_id) VALUES
 (1, 1), (1, 2),
 (2, 1), (2, 2),
 (3, 1), (3, 8), (3, 5),
 (4, 1), (4, 10), (4, 6),
 (5, 1), (5, 7), (5, 4),
 (6, 3), (6, 4), (6, 9),
 (7, 3), (7, 4),
 (8, 5),
 (9, 6), (9, 9),
 (10, 9);

INSERT INTO note_versions (note_id, previous_title, previous_content, edited_at) VALUES
 (1, 'Inheritance', 'Inheritance lets a subclass reuse code of a superclass.', NOW() - INTERVAL 5 DAY),
 (1, 'Java Inheritance Basics', 'Inheritance lets a subclass reuse fields and methods of a superclass using the extends keyword.', NOW() - INTERVAL 3 DAY);
