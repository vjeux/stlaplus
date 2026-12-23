(* Writes random inputs for ptl_to_trp: formulas DIR COUNT [SEED]. Most of them are correct, some have a mistake. *)

let () =
  let dir = Sys.argv.(1) and count = int_of_string Sys.argv.(2) in
  Random.init (if Array.length Sys.argv > 3 then int_of_string Sys.argv.(3) else 1);
  let pick l = List.nth l (Random.int (List.length l)) in
  let atoms = [ "p"; "q"; "r"; "s0"; "p_1"; "ab" ] in
  let term vars = if vars <> [] && Random.int 3 > 0 then pick vars else pick [ "c"; "d"; "e1" ] in
  let rec formula d vars temporal =
    if d = 0 then
      match Random.int 6 with
      | 0 -> pick [ "True"; "False" ]
      | 1 | 2 when vars <> [] || Random.int 3 = 0 -> Printf.sprintf "%s(%s)" (pick [ "f"; "g" ]) (String.concat "," (List.init (1 + Random.int 2) (fun _ -> term vars)))
      | _ -> pick atoms
    else
      let sub ?(v = vars) () = formula (Random.int d) v temporal in
      let sp () = pick [ ""; " "; "\n"; "  " ] in
      match Random.int (if temporal then 14 else 9) with
      | 0 | 1 -> "(" ^ sub () ^ sp () ^ "&" ^ sp () ^ sub () ^ ")"
      | 2 | 3 -> "(" ^ sub () ^ sp () ^ "|" ^ sp () ^ sub () ^ ")"
      | 4 -> "(" ^ sub () ^ pick [ "=>"; "->" ] ^ sub () ^ ")"
      | 5 -> "(" ^ sub () ^ pick [ "<=>"; "<->" ] ^ sub () ^ ")"
      | 6 -> pick [ "~"; "not " ] ^ "(" ^ sub () ^ ")"
      | 7 when temporal = false || Random.int 4 = 0 ->
          let v = pick [ "X"; "Y"; "Z" ] in
          Printf.sprintf "%s[%s](%s)" (pick [ "!"; "?" ]) v (sub ~v:(v :: vars) ())
      | 8 -> "~" ^ formula 0 vars temporal
      | 7 | 9 | 10 -> pick [ "always"; "always"; "alwaysp" ] ^ "(" ^ sub () ^ ")"
      | 11 -> pick [ "sometime"; "sometimep" ] ^ "(" ^ sub () ^ ")"
      | 12 -> "next(" ^ sub () ^ ")"
      | _ -> "(" ^ sub () ^ " " ^ pick [ "until"; "unless" ] ^ " " ^ sub () ^ ")"
  in
  for i = 0 to count - 1 do
    let f = formula (1 + Random.int 8) [] (Random.int 5 > 0) in
    let f = if Random.int 25 = 0 then (let k = Random.int (String.length f + 1) in String.sub f 0 k ^ pick [ ")"; "("; "#"; "skolem"; "; comment\n"; "" ] ^ String.sub f k (String.length f - k)) else f in
    let f = if Random.int 20 = 0 then "; a comment\n" ^ f else f in
    Out_channel.with_open_bin (Filename.concat dir (Printf.sprintf "%05d.ptl" i)) (fun oc -> output_string oc (f ^ "\n"))
  done
