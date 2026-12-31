---- MODULE SequenceThatFails ----
\* What fails with such a sequence names it as it stands there.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
D(x) == LET s == <<1, "a", <<>>>> IN IF x < 3 THEN s[x + 1] ELSE s[x + 1]
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<PrintT(D(n)), <<1, 2>>[1], IF n = 2 THEN Head(<<3, 4>>) ELSE 0>>
====
