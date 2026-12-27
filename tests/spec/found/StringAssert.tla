---- MODULE StringAssert ----
\* The second argument of Assert is worked out first, also where the first one is true: a text for each state. And one of them fails, in a group of actions.
EXTENDS Naturals, Sequences, TLC
Name == <<"red", "green", "blue", "black", "white", "gray">>
VARIABLES at, last, n
Init == at = [i \in 1..6 |-> 0] /\ last = "red" /\ n = 0
Move(i, j) == /\ i # j /\ at[i] < 2 /\ n < 6
              /\ Assert(~(at[i] = 1 /\ at[j] = 1 /\ last = "gray" /\ n = 5), "from " \o Name[i] \o " to " \o Name[j] \o " after " \o last)
              /\ at' = [at EXCEPT ![i] = @ + 1] /\ last' = (CHOOSE x \in {Name[i] \o "!", Name[j]} : Len(x) > 3) /\ n' = n + 1
Next == \E i, j \in 1..6 : Move(i, j)
====
