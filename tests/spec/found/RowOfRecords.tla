---- MODULE RowOfRecords ----
(* A sequence of records that has a form in the row, "one of" some values for each element. What Append, Tail, SubSeq, \o and EXCEPT put into it are records with numbers that are only known later. They have to come into the list of the row one by one, and what stands behind the
   end has to be 0 there: q and r come to the same sequence in several ways, so a state would count twice if something were left behind its end. *)
EXTENDS Integers, Sequences
VARIABLES q, r, n
\* form of q: sequence of 8 x one of 6
\* form of r: sequence of 2 x one of 6
Rec(i, j) == [val |-> i % 3, at |-> j % 2]
Init == q = <<>> /\ r = <<>> /\ n = 0
Next == /\ n' = (n + 1) % 4
        /\ \/ Len(q) < 4 /\ \E i \in 0..2 : q' = Append(q, Rec(i, n)) /\ UNCHANGED r
           \/ q # <<>> /\ q' = Tail(q) /\ r' = IF Len(r) < 2 THEN Append(r, Head(q)) ELSE SubSeq(r, 2, 2) \o <<Head(q)>>
           \/ q # <<>> /\ q' = [q EXCEPT ![Len(q)] = Rec(@.val + 1, n)] /\ UNCHANGED r
           \/ Len(q) > 2 /\ q' = SubSeq(q, 1, n % 3) /\ r' = <<>>
Small == Len(q) + Len(r) < 4
Inv == \A i \in 1..Len(q) : q[i].val \in 0..2
====
