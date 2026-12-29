---- MODULE UnchangedReplaced ----
\* The configuration puts another list in the place of the one that UNCHANGED names.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
other == <<y>>
A(k) == UNCHANGED vars
B(k) == IF k > 9 THEN 0 ELSE x' + y'
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x)>>
====
