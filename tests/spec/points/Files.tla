---- MODULE Files ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES a, f, s
Id(x) == x
Max(x, y) == IF x < y THEN y ELSE x
Min(x, y) == IF x < y THEN x ELSE y
Abs(x) == IF x < 0 THEN 0 - x ELSE x
RECURSIVE SumTo(_)
SumTo(j) == IF j <= 0 THEN 0 ELSE j + SumTo(j - 1)
RECURSIVE Sum(_)
Sum(j) == IF j < 0 THEN 0 ELSE f[j] + Sum(j - 1)
Na == (a < 5 /\ a' = a + 1 /\ UNCHANGED <<f, s>>)
Nf == (f[0] < 7 /\ f' = [f EXCEPT ![0] = @ + 1] /\ UNCHANGED <<a, s>>)
Ns == \E e \in 0..4 : (e \notin s /\ s' = s \cup {e} /\ UNCHANGED <<a, f>>)
Init == a = 0 /\ f = [e \in 0..1 |-> 0] /\ s = {}
Next == Nf \/ Na \/ Ns
====
