---- MODULE JoinedWithAnEmptySet ----
EXTENDS Integers, TLC
\* {} \cup S is S itself, and with another set TLC keeps both parts. With -terse it prints them as they were written (Questions.Join.of).
\* tlc: -terse
VARIABLES n, x, v
Init == n = 0 /\ x \in 1..3 /\ v = IF x = 1 THEN {<<1, 1>>} ELSE IF x = 2 THEN {} ELSE {1} \X {1, 2}
Next == n < 900 /\ n' = n + 1 /\ x' = x /\ v' = IF n = 850 THEN v \cup ({2} \X {3, 5, 7}) ELSE v
Say == n # 870 \/ PrintT(<<n, x, v>>)
====
