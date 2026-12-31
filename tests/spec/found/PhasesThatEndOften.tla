---- MODULE PhasesThatEndOften ----
\* Several workers that are slower than one usually was stop, and it is measured once more how fast one is. Here each phase ends like that, more than a thousand times: no state may get lost or be done twice, and each phase has to do at least one state, or the run would never end.
\* compiler: -Dstla.compile.crew=4 -Dstla.compile.crew.while=0 -Dstla.compile.crew.least=2 -Dstla.compile.crew.piece=2 -Dstla.compile.crew.order=true -Dstla.compile.crew.check=1 -Dstla.compile.after=5
EXTENDS Integers
VARIABLES a, b, s
Init == a = 0 /\ b = 0 /\ s = {}
Left == a < 60 /\ a' = a + 1 /\ UNCHANGED <<b, s>>
Right == b < 60 /\ b' = b + 1 /\ UNCHANGED <<a, s>>
Put == s' = s \cup {(a + b) % 5} /\ UNCHANGED <<a, b>>
Next == Left \/ Right \/ Put
Spec == Init /\ [][Next]_<<a, b, s>>
Fine == s \subseteq 0..4 /\ a \in 0..60 /\ b \in 0..60
====
