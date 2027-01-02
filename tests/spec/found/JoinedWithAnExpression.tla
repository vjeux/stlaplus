---- MODULE JoinedWithAnExpression ----
EXTENDS Integers, TLC
\* The set that is added stands in an IF: which one it is depends on more than the values in it (Questions.known).
VARIABLES n, v
Init == n = 0 /\ v = {1} \X {1, 2}
Next == n < 900 /\ n' = n + 1 /\ v' = IF n % 50 = 0 THEN {1} \X {1, 2} ELSE v \cup (IF n % 7 = 3 THEN {2} \X {3, 4} ELSE [1..2 -> {5, n % 3}])
Say == n % 50 # 11 \/ PrintT(<<n, v>>)
====
