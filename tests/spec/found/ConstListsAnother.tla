---- MODULE ConstListsAnother ----
\* C has its value before U has one, so nobody can notice then that C is not worked out again. Then U gets its value, and TLC keeps it as it was written: {3, 0} \cup 1..2, in this order. From now on, whoever asks for C lists U. After that, U comes in order.
\* All of it happens while the definitions get their values: Before goes through U before anybody has asked for C again, Asks asks, and Behind goes through U once more. Else it would be the search that shows it.
EXTENDS Integers, Sequences, TLC
CONSTANT C
VARIABLES x, out
RECURSIVE Go(_, _)
U == UNION {{3, 0}, 1..2}
OpC == IF U = {0, 1, 2, 3} THEN 1 ELSE 2
Use(q) == IF q > 90 THEN 0 ELSE C + q
Go(q, s) == IF q > 90 THEN {} ELSE {i \in s : PrintT(<<q, i>>)}
Before == Go(1, U) = {}
Asks == Use(1)
Behind == Go(2, U) = {}
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = <<Before, Asks, Behind, Use(x)>>
====
