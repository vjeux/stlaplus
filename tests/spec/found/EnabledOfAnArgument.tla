---- MODULE EnabledOfAnArgument ----
\* An instance puts w in place of v, so inside of an ENABLED v has two meanings: w in this state, and the v of the instance itself in the next one. An operator in Java asks the LAMBDA without a prime, also behind UNCHANGED. So the argument of S has one value for `n = k` in the LAMBDA and can have another
\* one in front of it. TLC puts it off and works it out again for somebody who asks in another way. From 1.45.0 to 1.50.0 it was worked out once for all who ask.
EXTENDS Integers, Sequences
VARIABLES v, w, out
J(q) == INSTANCE EnabledOfAnArgumentInst WITH v <- w, w <- v, k <- q
Init == v \in 0..2 /\ w \in 0..2 /\ out = <<>>
All(k) == <<J(k)!Call(0), J(k)!Call(v), J(k)!Twice(w), J(k)!Let(0), J(k)!Handed(0), J(k)!Primed(0), J(k)!Kept(0), J(k)!Row(v)>>
Next == \/ out = <<>> /\ out' = <<All(0), All(1), All(2)>> /\ UNCHANGED <<v, w>>
        \/ Len(out) = 3 /\ v' = 0 /\ w' = 0 /\ UNCHANGED out \* so the number of states says how many different answers there are
        \/ Len(out) = 3 /\ \E i \in 1..8 : v' = i /\ w' = (IF out[1][i] THEN 1 ELSE 0) + (IF out[2][i] THEN 2 ELSE 0) + (IF out[3][i] THEN 4 ELSE 0) /\ out' = <<0>>
====
