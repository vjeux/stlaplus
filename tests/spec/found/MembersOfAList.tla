---- MODULE MembersOfAList ----
(* Each element of q is one of a few known records, and TLC does not list the S of the Seq(S). The code finds out for each of them whether it is in S, and the answers are a table. Else each element would be a question, and so the whole sequence is one, with a new answer for nearly each state.
   The members of S are of two kinds, one is not in it, and Nat is no set that TLC could go through. *)
EXTENDS Integers, Sequences
VARIABLES q, n
Msgs == [t : {"a", "b"}, v : Nat] \cup [t : {"c"}]
All == {[t |-> "a", v |-> 1], [t |-> "b", v |-> 2], [t |-> "c"], [t |-> "a", v |-> 0 - 1]}
Init == q = <<>> /\ n = 0
Next == /\ n < 5 /\ n' = n + 1
        /\ \E m \in All : q' = Append(q, m)
Bad == \E i \in 1..Len(q) : q[i] = [t |-> "a", v |-> 0 - 1]
Fine == (q \in Seq(Msgs)) <=> ~Bad
====
