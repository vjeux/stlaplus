---- MODULE LazyCompared ----
(* Sets that TLC keeps as they were written, where it matters that it does not list them. {} \X Nat is empty although Nat has no end. And in the last step a member of S \ e stands beside one that it can't be compared with: TLC finds that because it looks at that one first, and
   ends with an error. In the step before, the same set has only numbers, and the invariant holds. *)
EXTENDS Integers, FiniteSets
VARIABLES n, k, e, h
S == {1, 2} \X {1, 2}
Init == n = 0 /\ k \in 0..99 /\ e = {} /\ h = <<>>
Next == /\ n < 39 /\ n' = n + 1 /\ UNCHANGED k /\ e' = (IF (n + k) % 5 = 0 THEN {} ELSE e \cup {<<1 + (n % 3), 1>>})
        /\ h' = <<Cardinality(({} \X Nat) \ e), (({} \X Nat) \ e) = {}, ({} \X Nat) \subseteq e, ((SUBSET {1, 2}) \X {}) \ e = {} \X {5}, Cardinality([{} -> Nat]),
                 (S \ e) = ({<<n % 3, 1>>, <<1, 2>>, <<2, 2>>} \ e), Cardinality((({1, 2} \X {1}) \cup ({2, 3} \X {1})) \ e), Cardinality({p \in S \cup e : p[1] = n % 4})>>
Inv == n < 38 \/ (S \ e) \subseteq ({<<IF n < 39 THEN 7 ELSE "a", 1>>} \cup S)
====
