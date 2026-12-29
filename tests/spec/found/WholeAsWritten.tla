---- MODULE WholeAsWritten ----
\* Constants that are sets and functions which TLC keeps as they were written. An ASSUME goes through them.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
U == {i \in UNION {{3, 0}, 1..2} : i # 1}
V == {<<i, j>> \in {3, 0} \X {2, 1} : i # j}
W == [f \in {2, 1} |-> {f, 0}]
X == {[a |-> i, b |-> {i}] : i \in {3, 1}}
Y == [i \in 1..2, j \in {4, 3} |-> i + j]
Z == {f \in [1..2 -> {5, 4}] : f[1] # f[2]}
Go(s) == {i \in s : PrintT(i)} # {}
ASSUME Go(U) /\ PrintT(<<V, W, X, Y, Z>>)
ASSUME \A p \in V : PrintT(p)
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<Go(U), V, W, X, DOMAIN Y, Z, ToString(<<U, V, W, X, Y, Z>>)>>
====
