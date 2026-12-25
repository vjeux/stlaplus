---- MODULE G13 ----
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES zz, n, v0, v1, v2, v3, v4, v5, v6, v7, v8, v9, v10, v11, v12, v13, v14, v15, v16, v17, v18
D == (-44)..(-44 + 62)
Init == n = 0 /\ v0 = <<>> /\ v1 = 2147483647 /\ v2 = [z0 \in 0..30 |-> FALSE] /\ v3 = 0 /\ v4 = [z1 \in 0..30 |-> FALSE] /\ v5 = <<>> /\ v6 = {} /\ v7 = (-256) /\ v8 = D /\ v9 = TRUE /\ v10 = {} /\ v11 = 1073741824 /\ v12 = [z2 \in 0..19 |-> (0 - 1073741824)] /\ v13 = [z3 \in 0..19 |-> 65536] /\ v14 = TRUE /\ v15 = 255 /\ v16 = {} /\ v17 = [z4 \in 0..30 |-> FALSE] /\ v18 = TRUE
A0 == n' = n + 1
  /\ v0' = (IF Len(v0) < 7 THEN Append(v0, Cardinality((v10 \ {(56 + (-44))}))) ELSE SubSeq(v0, 2, 3))
  /\ v1' = n
  /\ UNCHANGED v2
  /\ v3' = n
  /\ v4' = [v4 EXCEPT ![24] = (\E q6 \in ({} \cup ((26 + (-44))..(11 + (-44))) \cup {(13 + (-44))}) : q6 \in v6)]
  /\ v5' = (IF Len(v5) < 8 THEN Append(v5, v1) ELSE [v5 EXCEPT ![2] = v13[8]])
  /\ v6' = ({} \cup ((9 + (-44))..((n % 63) + (-44))) \cup {(37 + (-44))})
  /\ v7' = v7
  /\ v8' = (({} \cup (((n % 63) + (-44))..(((-1) % 63) + (-44))) \cup {(42 + (-44))}) \ ({((q7 * 11 + 0) % 63) + (-44) : q7 \in v8} \ {((q8 * 2 + 6) % 63) + (-44) : q8 \in v16}))
  /\ v9' = ((n * 35791394) \in (0 - 2147483647 - 1)..Cardinality(({} \cup ((19 + (-44))..(45 + (-44))) \cup {(55 + (-44))})))
  /\ v10' = (((v16 \ v8) \ (v16 \cup {(8 + (-44))})) \cup (IF v9 THEN (v10 \cup {(2 + (-44))}) ELSE (v6 \ {(31 + (-44))})))
  /\ v11' = (IF ((23 + (-44)) \in ({(4 + (-44)), (10 + (-44)), (51 + (-44))} \ {(46 + (-44))})) THEN (n * 3) ELSE 2147483647)
  /\ v12' = [v12 EXCEPT ![2] = (Cardinality(v10) \div 2147483647), ![((v3 \div 2147483647) % 20)] = n]
  /\ UNCHANGED v13
  /\ v14' = v4[9]
  /\ v15' = (LET q9 == v15 IN IF q9 > 0 THEN q9 - 1 ELSE q9 + 1)
  /\ v16' = (D \ ((v10 \ {(5 + (-44))}) \cap (IF (n % 5 = 1) THEN {} ELSE v8)))
  /\ UNCHANGED v17
  /\ v18' = v2[(Cardinality(v6) % 31)]
A1 == n' = n + 1 /\ (v12 = v13)
  /\ v0' = (IF Len(v0) < 5 THEN Append(v0, (IF Len(v5) > 0 THEN v5[1 + ((v3 % 62) % Len(v5))] ELSE 65535)) ELSE SubSeq(v0, 2, 3))
  /\ v1' = (LET q10 == (n * 3) IN IF q10 < 0 THEN -(q10 + 1) ELSE -q10)
  /\ v2' = [v2 EXCEPT ![2] = (Cardinality(v16) \in (IF Len(v5) > 0 THEN v5[1 + (23 % Len(v5))] ELSE 255)..v13[16])]
  /\ v3' = (((((IF Len(v0) > 0 THEN v0[1 + (52 % Len(v0))] ELSE 1073741824) \div 2) + ((IF v9 THEN v15 ELSE v15) \div 2)) \div 2) - ((LET q11 == v11 IN IF q11 < 0 THEN -(q11 + 1) ELSE -q11) \div 2))
  /\ v4' = [v4 EXCEPT ![(v1 % 31)] = (n > (IF Len(v5) > 0 THEN v5[1 + (5 % Len(v5))] ELSE 2147483646))]
  /\ UNCHANGED v5
  /\ v6' = (({(15 + (-44)), (51 + (-44)), (41 + (-44))} \ (v6 \cup {(53 + (-44))})) \ {((((v3 % 40000) * (0 - 50000)) % 63) + (-44))})
  /\ v7' = (LET q12 == (v7 \div 1000) IN IF q12 > 0 THEN q12 - 1 ELSE q12 + 1)
  /\ v8' = {((q13 * 5 + 0) % 63) + (-44) : q13 \in {((q14 * 5 + 2) % 63) + (-44) : q14 \in (v16 \ {(4 + (-44))})}}
  /\ v9' = ~~(\E q15 \in v8 : q15 % 4 = 1)
  /\ v10' = (D \ (D \cup ({} \cup {(26 + (-44)), (31 + (-44)), (10 + (-44))})))
  /\ UNCHANGED v11
  /\ v12' = [v12 EXCEPT ![(v15 % 20)] = (((LET q16 == 2147483646 IN IF q16 < 0 THEN -(q16 + 1) ELSE -q16) % 40000) * 50000)]
  /\ v13' = [v13 EXCEPT ![6] = (IF Len(v0) > 0 THEN v0[1 + ((v7 % 62) % Len(v0))] ELSE 65535), ![((LET q17 == (0 - 40000) IN IF q17 > 0 THEN q17 - 1 ELSE q17 + 1) % 20)] = Cardinality(v16)]
  /\ UNCHANGED v14
  /\ v15' = n
  /\ v16' = v8
  /\ UNCHANGED v17
  /\ v18' = ((n % 1073741824) \in (LET q18 == (LET q19 == v1 IN IF q19 > 0 THEN q19 - 1 ELSE q19 + 1) IN IF q18 < 0 THEN -(q18 + 1) ELSE -q18)..((0 - 2147483647 - 1) % 2))
A2 == n' = n + 1
  /\ v0' = (IF Len(v0) < 10 THEN Append(v0, v3) ELSE <<>>)
  /\ v1' = (LET q20 == (LET q21 == (LET q22 == 1073741824 IN IF q22 > 0 THEN q22 - 1 ELSE q22 + 1) IN IF q21 > 0 THEN q21 - 1 ELSE q21 + 1) IN IF q20 > 0 THEN q20 - 1 ELSE q20 + 1)
  /\ v2' = [v2 EXCEPT ![(2147483647 % 31)] = ((((0 - 2147483647) % 63) + (-44)) \in (v6 \ {(60 + (-44))}))]
  /\ v3' = n
  /\ v4' = [v4 EXCEPT ![(v11 % 31)] = (\A q23 \in (v10 \ {(6 + (-44))}) : q23 \in v10)]
  /\ v5' = (IF Len(v5) < 4 THEN Append(v5, (((LET q24 == v7 IN IF q24 < 0 THEN -(q24 + 1) ELSE -q24) % 40000) * 3)) ELSE SubSeq(v5, 2, 3))
  /\ v6' = (D \ v16)
  /\ v7' = (LET q25 == (n * (0 - 50000000)) IN IF q25 > 0 THEN q25 - 1 ELSE q25 + 1)
  /\ v8' = {((q26 * 2 + 2) % 63) + (-44) : q26 \in {((q27 * 11 + 3) % 63) + (-44) : q27 \in v8}}
  /\ v9' = v4[((LET q28 == v1 IN IF q28 < 0 THEN -(q28 + 1) ELSE -q28) % 31)]
  /\ v10' = ({} \cup ((((-2) % 63) + (-44))..((n % 63) + (-44))) \cup {(55 + (-44))})
  /\ v11' = n
  /\ v12' = [v12 EXCEPT ![((0 - 40000) % 20)] = (((LET q29 == v7 IN IF q29 < 0 THEN -(q29 + 1) ELSE -q29) % 40000) * 3)]
  /\ v13' = [v13 EXCEPT ![(v7 % 20)] = v13[(2147483647 % 20)], ![(n % 20)] = (v7 \div 7)]
  /\ v14' = ((n * 3) > Cardinality((D \ D)))
  /\ v15' = (n \div 7)
  /\ UNCHANGED v16
  /\ v17' = [v17 EXCEPT ![28] = ((v12 = v12) <=> (v7 \in v6))]
  /\ v18' = (v13 = v12)
Next == n < 8 /\ (A0 \/ A1 \/ A2)
I0 == (\A q30 \in (v6 \ {(42 + (-44)), (2 + (-44)), (36 + (-44))}) : q30 < n) \/ ~({((q31 * 2 + 5) % 63) + (-44) : q31 \in v10} = {q32 \in v6 : q32 < n}) \/ v17[(v3 % 31)]
C0 == (v12[(v7 % 20)] <= Cardinality(v10)) \/ (v12 = v12) \/ v2[((65535 % 1) % 31)]
Init2 == Init /\ zz = 0
Next2 == (Next /\ zz' = zz) \/ (zz < 51 /\ zz' = zz + 1 /\ UNCHANGED <<n, v0, v1, v2, v3, v4, v5, v6, v7, v8, v9, v10, v11, v12, v13, v14, v15, v16, v17, v18>>)
====
