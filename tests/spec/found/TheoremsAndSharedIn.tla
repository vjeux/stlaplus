---- MODULE TheoremsAndSharedIn ----
EXTENDS Integers, TLC
VARIABLES v, w
THEOREM Sum == v + w + v > 0
Add == v + w + v
Long(a) == IF a > 50 THEN 0 ELSE v + w + v + a + (IF a = 1 THEN 1 ELSE 2) + (IF a = 2 THEN 1 ELSE 2) + (IF a = 3 THEN 1 ELSE 2) + (IF a = 4 THEN 1 ELSE 2) + v
====
