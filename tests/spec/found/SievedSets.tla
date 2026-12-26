---- MODULE SievedSets ----
(* Filters over large sets that are made of other sets. TLC makes each member of them; the code only those for which the condition holds. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, r, f, g, t, w
Up == {q \in UNION {[1..k -> 0..3] : k \in 1..5} : \A i, j \in 1..Len(q) : (i < j => q[i] < q[j] + 1) /\ q[1] + Len(q) > 2}
Rec == {z \in [kind : {"b", "a", "c"}, to : 3..9, at : {5, 1, 2}, sort : BOOLEAN] : (z.kind = "a") = (z.to > z.at + 3) /\ (z.sort \/ z.to % 2 = 0)}
Fun == {h \in [{"p", "q", "r"} -> {{}, {1}, {2, 1}, {3}, {1, 2, 3}, {0, 3}, {0}, {2}}] : h["p"] \cup h["q"] = h["r"] /\ h["p"] # {} /\ Cardinality(h["r"]) < 3}
Gra == {e \in SUBSET ({1, 2, 3} \X {1, 2, 3}) : (\A x \in e : <<x[2], x[1]>> \in e) /\ Cardinality(e) \in {2, 3}}
Tup == {y \in (0..5) \X {"u", "v"} \X SUBSET {1, 2, 3} : y[1] \in y[3] /\ (y[2] = "v" => Cardinality(y[3]) = 2)}
Seqs == {q \in [1..4 -> {"x", "y", "z", "w"}] : q[1] # q[2] /\ Head(q) = q[4] /\ Append(Tail(q), "y")[3] = SubSeq(q, 1, 4)[4] /\ (q \o <<"x">>)[3] # "z"}
Init == (n = 0 /\ s \in Up /\ r \in Rec /\ f = 0 /\ g = {} /\ t = <<>> /\ w = <<>>) \/ (n = 1 /\ s = <<>> /\ r = 0 /\ f \in Fun /\ g \in Gra /\ t = 0 /\ w = 0) \/ (n = 2 /\ s = 0 /\ r = 0 /\ f = 0 /\ g = {} /\ t \in Tup /\ w \in Seqs)
Next == n < 3 /\ n' = 3 /\ s' = s /\ r' = (IF n = 0 THEN r.to ELSE 0) /\ UNCHANGED <<f, g>> /\ t' = (IF n = 2 THEN t[1] ELSE 0) /\ w' = (IF n = 2 THEN Len(w) ELSE 0)
Inv == n # 3 \/ s # <<3, 3, 3, 3>> \/ r > 0
====
