---- MODULE HeardThroughOneModule ----
EXTENDS Integers, Sequences, TLC

VARIABLE n
OpC == Print(<<"asked", 0>>, 5)
I == INSTANCE HeardThroughOneModulea WITH E <- 1
Twice(p) == p + p + n
Same(p) == p = p + 0 * n
Keeps(p) == LET k == p IN k + I!Get * 2
Asked == [][Twice(I!Get + n)' > 0]_n
Init == n = 0
Next == n < 3 /\ n' = n + 1 /\ TRUE
====
