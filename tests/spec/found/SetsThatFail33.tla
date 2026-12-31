---- MODULE SetsThatFail33 ----
\* The first times this place is worked out all goes well, and then a member can't be compared, a part is no set or no truth value, or a CHOOSE fails: TLC says so at its place, with its two sides in its order, and at the moment when it makes the set and not later.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
D(S, x) == Print("a", S) \subseteq Print("b", {x})
E(x) == IF x < 2 THEN D({2, 1}, x) ELSE D({"a"}, x)
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<PrintT(n), E(n), E(n)>>
====
