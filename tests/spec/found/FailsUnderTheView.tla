---- MODULE FailsUnderTheView ----
EXTENDS Integers, Sequences, TLC
VARIABLES n, v
vars == <<n, v>>
Init == n = 0 /\ v = 0
Next == n < 11 /\ n' = n + 1 /\ (IF (n > 0 => ToString(v) # "") THEN v' = Nat \X {n} ELSE v' = {n})
Vw == n
Spec == Init /\ [][Next]_vars
Live == (n = 1) ~> (n = 3)
====
