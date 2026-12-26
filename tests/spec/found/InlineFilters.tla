---- MODULE InlineFilters ----
(* Initial states from filters that stand in the formula itself, over records, functions, tuples, subsets and a union. The code goes through the first three without values for the members, and through the others by the parts. *)
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, r, f, t, g, q
Init == \/ n = 0 /\ r \in {z \in [b : 0..12, w : 0..12, on : BOOLEAN] : z.b + z.w \in 1..12 /\ (z.on = (z.b > z.w))} /\ f = 0 /\ t = 0 /\ g = {} /\ q = <<>>
        \/ n = 1 /\ r = 0 /\ f \in {h \in [{"p", "q", "r"} -> 0..8] : h["p"] + h["q"] = h["r"] /\ h["p"] # h["q"]} /\ t = 0 /\ g = {} /\ q = <<>>
        \/ n = 2 /\ r = 0 /\ f = 0 /\ t \in {y \in (0..9) \X {"u", "v"} \X (3..9) : y[1] < y[3] /\ (y[2] = "u" => y[1] % 2 = 0)} /\ g = {} /\ q = <<>>
        \/ n = 3 /\ r = 0 /\ f = 0 /\ t = 0 /\ g \in {e \in SUBSET (1..9) : Cardinality(e) = 3 /\ \A x \in e : x + 1 \notin e} /\ q = <<>>
        \/ n = 4 /\ r = 0 /\ f = 0 /\ t = 0 /\ g = {} /\ q \in {s \in UNION {[1..k -> 0..3] : k \in 1..5} : \A i, j \in 1..Len(s) : i < j => s[i] <= s[j]}
Next == n < 5 /\ n' = 5 /\ UNCHANGED <<f, t, g, q>> /\ r' = (IF n = 0 THEN r.b * r.w ELSE 0)
Inv == n # 5 \/ q # <<0, 1, 1, 2, 3>>
====
