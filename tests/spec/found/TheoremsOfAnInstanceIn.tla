---- MODULE TheoremsOfAnInstanceIn ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLE v
THEOREM Low == v < 3 + k
THEOREM Up == v' > v - k
THEOREM Said == PrintT(<<"said", v, k>>)
\* Only through the name of a theorem do these need v and k.
Asks(a) == IF a > 50 THEN FALSE ELSE Low
Far(a) == IF a > 50 THEN 0 ELSE LET b == a + 1 IN (IF Asks(b) THEN 1 ELSE 2) + (IF Asks(b + 1) THEN 10 ELSE 20) + (IF Low THEN 100 ELSE 200) + (IF b = 3 THEN 1 ELSE 2) + (IF b = 4 THEN 1 ELSE 2)
Pairs(a) == \A q, r \in {a, 1} : Low \/ (q + r > 0 /\ Asks(q))
Next2(a) == a >= 0 /\ Up
Steps(a) == \E q, r \in {a, 1} : Up /\ q + r >= 0
====
