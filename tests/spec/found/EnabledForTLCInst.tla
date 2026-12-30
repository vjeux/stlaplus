---- MODULE EnabledForTLCInst ----
EXTENDS Integers, Sequences
VARIABLES v, w
Is == Len(SelectSeq(<<0, 1, 2, 5, 5>>, LAMBDA q : q = v))
I == INSTANCE EnabledForTLCUnch WITH p <- Is, q <- w
A(i, j) == v' = i /\ w' = j
If(i, j) == ENABLED (A(i, j) /\ (IF Is' = Is THEN w' = w ELSE w' = 2))
Implies(i, j) == ENABLED (A(i, j) /\ (Is' = Is => w' = w))
Cases(i, j) == ENABLED (A(i, j) /\ (CASE Is' = 1 -> w' = w [] OTHER -> w' = 2))
Set(i, j) == ENABLED (A(i, j) /\ \E k \in {Is', 7} : w' = k)
Value(i, j) == ENABLED (A(i, j) /\ w' = Is')
Member(i, j) == ENABLED (A(i, j) /\ w' \in {Is', 7})
Left(i, j) == ENABLED (A(i, j) /\ Is' = 1)
Same(i, j) == ENABLED (A(i, j) /\ UNCHANGED Is)
Square(i, j) == ENABLED (A(i, j) /\ [v' = 9]_(Is))
Angle(i, j) == ENABLED (A(i, j) /\ <<v' = i>>_(Is))
Inner(i, j) == ENABLED (A(i, j) /\ LET a == v IN ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED a))
Stay(i, j) == ENABLED (A(i, j) /\ I!Stay)
Both(i, j) == ENABLED (A(i, j) /\ I!Both)
Next == v' = (v + 1) % 3 /\ w' = w
Fair == WF_(Is)(Next)
====
