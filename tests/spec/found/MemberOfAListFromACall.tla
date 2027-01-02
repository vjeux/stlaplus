---- MODULE MemberOfAListFromACall ----
\* The same for a member of a list of /\ or \/, in a definition that calls another one.
EXTENDS Integers
VARIABLE x
Both(v) == /\ x > 2
           /\ \/ x = 7
              \/ v
Says(v) == IF Both(v) THEN 1 ELSE 2
Init == x = 0
Next == x' = IF x = 20 THEN Says(x + 1) ELSE x + 1
====
