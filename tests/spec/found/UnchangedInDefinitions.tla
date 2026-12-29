---- MODULE UnchangedInDefinitions ----
\* UNCHANGED for a variable, for tuples inside of each other, for the empty one, for a sum, and for an argument.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
A(k) == k >= 0 /\ UNCHANGED y
B(k) == IF UNCHANGED vars THEN 1 ELSE IF UNCHANGED <<y, <<y>>>> THEN 2 ELSE IF UNCHANGED <<x>> THEN 3 ELSE 4
C(k) == UNCHANGED <<>>
D(k) == <<UNCHANGED (x + y - x), UNCHANGED <<y, k>>, k = 0 \/ UNCHANGED y>>
E(k) == LET two == <<y, x>> one == <<y>> IN <<UNCHANGED two, k >= 0 /\ UNCHANGED one, UNCHANGED <<one, y>>>>
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(x), D(x), E(x)>>
====
