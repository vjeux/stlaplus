---- MODULE LazySets ----
(* Sets that TLC keeps as they were written, such as S \X S, and what is made from them: (S \X S) \ e, a filter, \cup and \cap. The code has a bit for each member, so nobody has to ask for a list: \E goes through the bits, Cardinality counts them, = and \subseteq compare them.
   Two shows what depends on the order: \E and CHOOSE put the set in order and find <<1, 1>> first, but c' \in Two \ {c} goes through the first product and then through the second one, and finds <<3, 1>> first. First prints the states in the order in which they
   are found. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES e, f, n, c
S == 1..3
Two == ({3} \X {1, 2}) \cup ({1, 2} \X {1})
Rest == (S \X S) \ e
Line == {p \in S \X S : p[1] = n % 4}
Init == e = {} /\ f = {} /\ n = 0 /\ c = <<0, 0>>
Next == /\ n < 7 /\ n' = n + 1
        /\ \/ \E p \in Rest : e' = e \cup {p} /\ c' = p /\ UNCHANGED f
           \/ \E p \in (Two \ e) \cap Line : e' = e \cup {p} /\ c' = <<p[2], 7>> /\ UNCHANGED f
           \/ \E p \in (SUBSET S) \ f : f' = f \cup {p} /\ c' = (IF e = S \X S THEN <<9, 9>> ELSE <<Cardinality(p), 0>>) /\ UNCHANGED e /\ Cardinality(f) < 2
           \/ e = {} /\ c' \in (Two \ {c}) /\ e' = {c', <<9, 9>>} /\ UNCHANGED f
           \/ e = {} /\ \E p \in ((S \X S) \ {<<1, 1>>}) \ {<<n, 2>>} : e' = {p} /\ c' = <<0, n % 2>> /\ UNCHANGED f
Small == Cardinality(e) < 3
First == n # 2 \/ PrintT(<<e, c, CHOOSE p \in Rest : TRUE, CHOOSE p \in Two \ e : TRUE, CHOOSE p \in (SUBSET S) \ f : p # {}>>)
Counts == Cardinality(Rest) + Cardinality(e \cap (S \X S)) = 9 /\ Cardinality(Line \cup {c}) = (IF n % 4 = 0 THEN 1 ELSE IF c \in Line THEN 3 ELSE 4) /\ Cardinality(Rest \cap Two) = Cardinality(Two \ e)
Same == /\ (Rest = S \X S) = (e \cap (S \X S) = {}) /\ (Two \ e = Two) = (e \cap Two = {}) /\ (Rest = {}) = (S \X S \subseteq e)
        /\ Rest \cup (e \cap (S \X S)) = S \X S /\ (Line \subseteq Rest) = (Line \cap e = {}) /\ (Rest \subseteq Line \cup Two) = (\A p \in Rest : p \in Two \/ p[1] = n % 4)
====
