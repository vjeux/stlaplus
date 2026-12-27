---- MODULE GroupOrder ----
\* TLC makes an action for each member of S, two of them each time. A large set, so one code stands for all of them. The error has to come in the state in which TLC finds it, with the action and its arguments in the trace.
EXTENDS Naturals, Sequences, TLC
S == 1..40
VARIABLES x, q
Init == x = 0 /\ q = <<>>
Add(i, j) == /\ Len(q) < 3 /\ (i + j) % 7 = x % 7 /\ q' = Append(q, <<i, j>>) /\ x' = (x + i) % 11
Drop(i) == /\ q # <<>> /\ Head(q)[1] = i /\ q' = Tail(q) /\ x' = x
Next == \E i \in S : \/ \E j \in {1, 2, 3} : Add(i, j)
                     \/ Drop(i)
Inv == ~(Len(q) = 3 /\ q[1][1] = 38 /\ q[2][1] = 21 /\ q[3] = <<13, 3>>)
====
