---- MODULE WholeError ----
\* Errors in constants: TLC swallows them, and works the definition out again for each use.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
A == \A i \in 0..2 : PrintT(<<"a", i>>) /\ 1 \div (2 - i) >= 0
B == {i \in 1..3 : IF i = 3 THEN 7 ELSE PrintT(<<"b", i>>)}
C == \E i \in 1..2 : PrintT(<<"c", i>>) /\ i = TLCGet(77)
Use(k) == k > 5 \/ A
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<x < 1 \/ Use(x)>>
====
