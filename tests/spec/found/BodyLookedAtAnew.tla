---- MODULE BodyLookedAtAnew ----
\* While several workers search, one of them makes code, and the tool that answers questions for it goes through the loops over B in Put. Until 1.50.0 it marked the body of that loop at the node that all workers share, and from then on it had to be looked at once more, for everybody. Whoever was in the middle
\* of that very body took P \/ Q for P \in Q: "Attempted to check if the value: FALSE is an element of the boolean FALSE". It took some thousand runs to see that once. `-Dstla.nodes=check` ends a run with 99 as soon as somebody does that.
\* workers: 4
\* compiler: -Dstla.nodes=check
EXTENDS Integers, FiniteSets
CONSTANT N
VARIABLES store, head, up, n
Ids == 1..N
Own == [i \in Ids |-> <<"V", i>>]
New == [i \in Ids |-> <<"T", i>>]
Names == {Own[i] : i \in Ids} \cup {New[i] : i \in Ids}
Old == {i \in Ids : head # <<>> /\ head[i][1] = "V"}
Some == {B \in SUBSET Old : B # {} /\ Cardinality(B) <= 1}
Near(f) == \E i \in Ids : f[2] = i \/ f[2] = i + N
Init == store = [f \in Names |-> IF f[1] = "V" THEN "there" ELSE "none"] /\ head = Own /\ up = {} /\ n = 0
Put(B) == up = {} /\ store' = [f \in Names |-> IF f \in {New[j] : j \in B} THEN "there" ELSE store[f]] /\ up' = {New[j] : j \in B} /\ UNCHANGED <<head, n>>
Swap == up # {} /\ head' = [i \in Ids |-> IF New[i] \in up THEN New[i] ELSE head[i]] /\ up' = {} /\ UNCHANGED <<store, n>>
Gone == n < 4 /\ n' = n + 1 /\ store' = [f \in Names |-> IF store[f] = "there" /\ f \notin {head[i] : i \in Ids} \cup up THEN "gone" ELSE store[f]] /\ UNCHANGED <<head, up>>
Tick == n < 4 /\ n' = n + 1 /\ UNCHANGED <<store, head, up>>
Next == (\E B \in Some : Put(B)) \/ Swap \/ Gone \/ Tick
Inv == (\A f \in Names : Near(f)) /\ \A i \in Ids : store[head[i]] = "there" \/ store[head[i]] = "none"
====
