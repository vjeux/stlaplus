---- MODULE OwnWriting ----
EXTENDS Integers, OwnWriter
\* java: OwnWriter
\* The set stands in a state and is a constant: whoever writes into it changes more than TLC, or less.
VARIABLES n, s, k
C == {3, 1, 2}
Init == n = 0 /\ s = {3, 1, 2} /\ k = {}
Next == /\ n % 20 # 7 \/ Write(IF n > 30 THEN C ELSE s) = 1
        /\ n' = (n + 1) % 60
        /\ s' = IF n % 7 = 0 THEN {n % 5, 3, 1} ELSE s
        /\ k' = IF n % 3 = 0 THEN C ELSE k
Inv == n < 100
====
