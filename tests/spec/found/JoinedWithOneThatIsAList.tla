---- MODULE JoinedWithOneThatIsAList ----
EXTENDS Integers, TLC
\* s is a list, so the UNION is one as soon as it is worked out, and TLC puts a list in front of a set that it keeps as it was written. So the member with {1, 2} stays, and not the one with 1..2 (Terms.added).
VARIABLES n, s, v
Init == n = 0 /\ s = {<<1, {1, 2}>>} /\ v = {1} \X {1..2}
Next == /\ n < 900 /\ n' = n + 1
        /\ s' = IF n % 9 = 0 THEN {<<1, {1, 2}>>} ELSE s \cup {<<n % 7, {n}>>}
        /\ v' = IF n % 50 = 0 THEN {1} \X {1..2} ELSE v \cup UNION {s, {<<2, {n % 3}>>}}
Say == n % 50 \notin {1, 7} \/ PrintT(<<n, v>>)
====
