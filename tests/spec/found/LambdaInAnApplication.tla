---- MODULE LambdaInAnApplication ----
\* What stands in front of [1] is worked out with the note that a function may stay without a list. SelectSeq asks its LAMBDA without that note: so each function in there gets its list, and prints, also where only its domain counts.
EXTENDS Integers, Sequences, TLC
VARIABLE n
First(l, P(_)) == SelectSeq(l, LAMBDA x : P(x) \/ x = 3)[1]
D(l) == SelectSeq(l, LAMBDA x : DOMAIN [y \in 1..2 |-> Print(<<"in", x, y>>, y)] = {1, 2})[1]
E(l) == First(l, LAMBDA x : DOMAIN [y \in {2, 1} |-> Print(<<"by", x, y>>, y)] = {1})
\* LAMBDA x : 1 is the number 1 for TLC. So SelectSeq gets no operator, and says so.
One(l, P(_)) == SelectSeq(l, P)
Wrong(l) == One(l, LAMBDA x : 1) = <<>>
Inv == D(<<n, 2, 3>>) = n /\ E(<<n, 5, 3>>) = 3 /\ (n < 2 \/ Wrong(<<1>>))
Init == n = 0
Next == n < 3 /\ n' = n + 1
====
