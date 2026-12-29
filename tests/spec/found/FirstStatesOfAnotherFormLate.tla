---- MODULE FirstStatesOfAnotherFormLate ----
\* Thousands of initial states come before the first one whose value is written in another way. Then the states begin again, and none may count twice.
EXTENDS Integers
VARIABLES n, v
Init == n \in 1..9000 /\ (v = IF n # 8999 THEN <<{0, 1}>> ELSE <<0..1>>)
Next == n > 8990 /\ n < 9010 /\ n' = n + 1 /\ v' = v
====
