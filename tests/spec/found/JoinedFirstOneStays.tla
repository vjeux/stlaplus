---- MODULE JoinedFirstOneStays ----
EXTENDS Integers, TLC
\* <<1, 1..2>> and <<1, {1, 2}>> are equal. Of two equal members TLC keeps the one that was there first, and it prints them in two ways (Terms.joined).
VARIABLES n, v
Init == n = 0 /\ v = {1} \X {1..2}
Next == n < 900 /\ n' = n + 1 /\ v' = IF n % 50 = 0 THEN {1} \X {1..2} ELSE v \cup ({1, 2 + (n % 3)} \X {{1, 2}})
Say == n % 50 # 7 \/ PrintT(<<n, v>>)
====
