---- MODULE HeardBehindAConstant ----
EXTENDS Integers, Sequences, TLC
CONSTANT C
VARIABLE n
Far == Print(<<"asked", 0>>, 5)
OpC == Far
Twice(p) == p + p + n
Same(p) == p = p + 0 * n
Keeps(p) == LET k == p IN k + C * 2
Asked == [][Twice(C + n)' > 0]_n
Init == n = 0
Next == n < 3 /\ n' = n + 1 /\ TRUE
====
