---- MODULE ConstantOfAnAlias ----
\* The definitions of the extended module are worked out with the constant's own value for many states. Only the alias uses them with something else in its place, so the evaluator hears of that when it knows all these places already, and has to look at them once more.
EXTENDS Integers, Sequences, ConstantOfAnAliasa
VARIABLES n, out
W == INSTANCE ConstantOfAnAliasa WITH K <- n + 2
Q == <<11, 12, 13, 14, 15, 16, 17, 18>>
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<Row(n), At(Q, n), Row(5), At(Q, 3)>>
Inv == n < 4
Shown == [n |-> n, mine |-> Row(n), at |-> At(Q, n), other |-> W!Row(n), there |-> W!At(Q, n), again |-> Row(1), last |-> At(Q, 2)]
====
