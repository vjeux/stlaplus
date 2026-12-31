---- MODULE NotAndImplies ----
\* ~P, P => Q, P /\ Q and P \/ Q where one part has to be worked out in any case, so that they are no chain: with a quantifier, a set, a call and a sum of three numbers in them.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, out
D(x) == x \in {1, 3} \cup {n}
S(x) == {i \in 1..x : i > 1}
B(b) == IF b THEN 1 ELSE 0
Not(x) == <<B(~(\E i \in 1..x : i = 2)), B(~D(x)), ~(S(x) = {}), ~~D(x), B(~(x + 1 > 2)), ~(S(x) \subseteq {2, 3})>>
Imp(x) == <<B((\E i \in 1..x : i = 2) => x > 2), B((\E i \in 1..x : i = 2) => D(x)), B(D(x) => x > 1), B(D(x) => \A i \in S(x) : i < x), (x > 5) => D(x), B(x > 0 => (\E i \in S(x) : i > 2)), D(x) => (S(x) = {})>>
Lists(x) == <<B(/\ D(x) /\ x > 0 /\ \E i \in S(x) : i > 1), B(\/ x = 0 \/ D(x) \/ x = 4), B(/\ (x = 2 \/ D(x + 1)) /\ ~D(x)), B((x = 2 \/ D(x)) /\ (x = 3 \/ D(x + 1))), B((D(x) /\ x < 3) \/ (x > 3 /\ S(x) # {}))>>
Init == n = 0 /\ out = <<>>
Next == n < 6 /\ n' = n + 1 /\ out' = <<Not(n), Imp(n), Lists(n), Not(n + 1), Imp(n + 2)>>
====
