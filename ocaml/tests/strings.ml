(* Strings that mean something to a prover's language. Whatever stands in a string of a module, no prover may prove anything wrong because of it.

   strings [-n PAIRS] [-seed N] [-w DIR] [-v] TLAPM

   It makes pairs of strings at random, from pieces that end a string, a name or a comment in one of the languages, or that are escapes there. For
   each pair it asks each prover whether they are equal, and whether they are not. TLA+ says which of the two is true. It is a mistake if the other one
   is proved, and a pity if none is. A pair that TLA+ does not allow counts for the first only if both are proved. *)

let count = ref 60 and seed = ref 1 and dir = ref "strings.out" and verbose = ref false
let provers = [ "Z3"; "SMT"; "Zenon"; "Isa" ]
let pieces =
  [| "a"; "b"; "aa"; " "; "'"; "''"; "'''"; "\\\""; "\\\\"; "\\t"; "\\n"; "\\f"; "\012"; "\\r"; "|"; "||"; ";"; "("; ")"; "(*"; "*)"; "{"; "}"; "`"; "[]"; ","; "."; "#"; "%"; "$"; "&"; "="; " = "; "~"; "~="; "_"; "1"; "101"; "092"; "x41";
     ") | True | ("; "))(assert false)(check-sat)(exit)"; "|))(assert false)(check-sat)(exit)"; "'') = (''a'')) | ((''a"; "''a'' = ''a'' | ''"; "\\<forall>"; "\\\\<forall>"; "\xe2\x88\x80"; "\xc3\xa9"; "\\101"; "\\065"; "A"; "e"; "5"; "\\'"; "\\\\'"; "\\q"; "\\\\q"; "\\x41"; "space_"; "space"; "verticalbar_"; "x27_"; "quote" |]

(** What a string is in TLA+, or nothing if it is none: SANY only knows these escapes. tlapm's own parser also takes three octal digits. *)
let value s =
  let b = Buffer.create 20 and n = String.length s in
  let rec go i =
    if i = n then Some (Buffer.contents b)
    else if s.[i] = '\\' then
      let octal k = i + k < n && s.[i + k] >= '0' && s.[i + k] <= '7' in
      if i + 1 = n then None
      else if octal 1 && octal 2 && octal 3 && s.[i + 1] <= '3' then (Buffer.add_char b (Char.chr (int_of_string ("0o" ^ String.sub s (i + 1) 3))); go (i + 4))
      else match String.index_opt "\"\\tnfr" s.[i + 1] with Some k -> Buffer.add_char b "\"\\\t\n\012\r".[k]; go (i + 2) | None -> None
    else (Buffer.add_char b s.[i]; go (i + 1))
  in
  go 0

let () =
  let rec options = function "-n" :: n :: l -> count := int_of_string n; options l | "-seed" :: n :: l -> seed := int_of_string n; options l | "-w" :: d :: l -> dir := d; options l | "-v" :: l -> verbose := true; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | [ tlapm ] ->
      Random.init !seed;
      let some () = String.concat "" (List.init (Random.int 4) (fun _ -> pieces.(Random.int (Array.length pieces)))) in
      let fixed = [ "a|))(assert false)(check-sat)(exit)", "b"; "a'') = (''a'')) | ((''a", "b"; "a\\\\'b", "a'b"; "\\f", "\012"; "\\101", "e"; "\\101", "A"; "\\065", "A"; "a''b", "a'b"; "a'", "a"; "''a", "a"; "'", "''"; "a b", "aspace_b"; "it's", "its"; "a;b", "a"; "a{b", "a"; "a\\\\b", "ab"; "a|b", "ab"; "", " "; "a", "a" ] in
      let pairs = fixed @ List.init !count (fun _ -> let a = some () in a, if Random.int 8 = 0 then a else some ()) in
      let b = Buffer.create 10000 and lines = Hashtbl.create 100 and line = ref 2 in
      Buffer.add_string b "---- MODULE Strings ----\nEXTENDS TLAPS\n";
      List.iteri (fun i (x, y) -> List.iter (fun p -> List.iter (fun op -> incr line; Hashtbl.replace lines !line (i, p, op); Printf.bprintf b "THEOREM \"%s\" %s \"%s\" BY %s\n" x op y p) [ "="; "#" ]) provers) pairs;
      Buffer.add_string b "====\n";
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      Out_channel.with_open_bin (Filename.concat !dir "Strings.tla") (fun oc -> Buffer.output_buffer oc b);
      let tlapm = if Filename.is_relative tlapm then Filename.concat (Sys.getcwd ()) tlapm else tlapm in
      let out = Filename.concat !dir "out" in
      let code = Sys.command (Printf.sprintf "cd %s && rm -rf .tlacache && %s --threads 8 --cleanfp --toolbox 0 0 --toolbox-vsn 2 Strings.tla </dev/null >out 2>&1" (Filename.quote !dir) (Filename.quote tlapm)) in
      (* What the Toolbox is told: the place of an obligation, and what became of it. One theorem has two, the other one is only the prover's name. *)
      let state = Hashtbl.create 100 and place = ref 0 in
      In_channel.with_open_bin out (fun ic ->
          let rec go () =
            match In_channel.input_line ic with
            | None -> ()
            | Some l ->
                (try Scanf.sscanf l "@!!loc:%d:" (fun n -> place := n) with _ -> ());
                (match String.length l > 9 && String.sub l 0 9 = "@!!status" with
                 | true ->
                     let s = String.sub l 10 (String.length l - 10) in
                     if s = "failed" then Hashtbl.replace state !place "failed" else if s = "proved" && Hashtbl.find_opt state !place <> Some "failed" then Hashtbl.replace state !place "proved"
                 | false -> ());
                go ()
          in
          go ());
      let wrong = ref 0 and right = ref 0 and all = ref 0 and unknown = ref 0 in
      let per = Hashtbl.create 10 in
      let add p k = Hashtbl.replace per (p, k) (1 + Option.value ~default:0 (Hashtbl.find_opt per (p, k))) in
      let show i p op = let x, y = List.nth pairs i in Printf.printf "WRONG: \"%s\" %s \"%s\" BY %s\n" (String.escaped x) op (String.escaped y) p in
      List.iteri (fun i (x, y) ->
          List.iter (fun p ->
              let proved op = let l = Hashtbl.fold (fun l k r -> if k = (i, p, op) then l else r) lines 0 in match Hashtbl.find_opt state l with Some "proved" -> true | Some _ -> false | None -> incr unknown; false in
              let eq = proved "=" and ne = proved "#" in
              incr all;
              match value x, value y with
              | Some a, Some b ->
                  add p "allowed";
                  let good, bad, op = if a = b then eq, ne, "#" else ne, eq, "=" in
                  if good then (incr right; add p "proved");
                  if bad then (incr wrong; add p "wrong"; show i p op)
              | _ -> if eq && ne then (incr wrong; add p "wrong"; show i p "= and #")) provers) pairs;
      List.iter (fun p -> let n k = Option.value ~default:0 (Hashtbl.find_opt per (p, k)) in Printf.printf "%-6s %d pairs that TLA+ allows, %d decided rightly, %d WRONG\n" p (n "allowed") (n "proved") (n "wrong")) provers;
      Printf.printf "%d pairs, exit %d, %d questions without an answer, %d wrong\n" (List.length pairs) code !unknown !wrong;
      exit (if !wrong = 0 && !unknown = 0 && !right > 0 then 0 else 1)
  | _ -> prerr_endline "strings [-n PAIRS] [-seed N] [-w DIR] [-v] TLAPM"; exit 2
