---- MODULE Folds ----
EXTENDS Integers, Sequences, FiniteSets, FiniteSetsExt, SequencesExt, Functions, TLC
VARIABLES n, w, s, f, x
Add(a, b) == a + b
Two(a, b) == 2 * a + b
Pair(a, b) == <<a, b>>
Big(a) == a > 2
vals == <<FoldSet(Add, 0, s), FoldSet(Two, n, s), FoldFunction(Add, 1, f), FoldFunction(LAMBDA a, b : a * 2 - b, 1, f), FoldFunctionOnSet(+, 0, f, s \cap DOMAIN f), FoldSeq(Two, 0, w), FoldLeft(Two, 1, w), FoldRight(Two, w, 1),
  FoldLeft(Pair, 0, w), FoldRight(Pair, w, 0), FoldLeftDomain(Two, 1, w), FoldRightDomain(Two, w, 1), Quantify(s, Big), SelectInSeq(w, Big), SelectLastInSeq(w, Big), SelectSeq(w, Big), SelectSeq(<<w, w, <<1>>>>, LAMBDA v : Len(v) > 1),
  FoldSet(LAMBDA a, b : b \cup {a + n}, {}, s), FoldFunction(LAMBDA a, b : <<a, n>> \o b, w, f), FoldLeft(LAMBDA a, b : IF b > 2 THEN a ELSE a + 1, 0, w)>>
Init == n = 0 /\ w = <<>> /\ s = {} /\ f = [i \in 1..3 |-> 0] /\ x = 0
Next == /\ n < 5 /\ n' = n + 1
        /\ \/ \E a \in 1..4 : w' = Append(w, a) /\ UNCHANGED <<s, f>>
           \/ \E a \in 1..4 : s' = s \cup {a} /\ w' = <<n>> \o w /\ UNCHANGED f
           \/ \E a \in 1..3 : f' = [f EXCEPT ![a] = @ + n] /\ UNCHANGED <<s, w>>
           \/ w # <<>> /\ w' = Tail(w) /\ UNCHANGED <<s, f>>
        /\ x' = vals'
vals2 == x
Inv == n # 5 \/ s # {1, 2} \/ PrintT(<<n, w, s, f, x>>)
====
