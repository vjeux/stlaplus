(* Damages files, to see whether both programs refuse them in the same way.

     broken SEED COUNT DIR FILES...

   Writes COUNT files into DIR. Each of them is one of FILES with one to three pieces that were taken away, doubled, exchanged or
   replaced by others from the same file. The name stays that of the original, since TLA+ wants the module to have it: the files are
   DIR/1/NAME, DIR/2/NAME and so on, with links to the other modules or axioms that stand beside the original. *)

let rnd = Random.State.int
let read f = In_channel.with_open_bin f In_channel.input_all

(** Words, numbers, strings, spaces, line ends and signs. *)
let token = Str.regexp "[A-Za-z_][A-Za-z0-9_]*\\|[0-9]+\\|\"[^\"\n]*\"\\| +\\|\n\\|[-+*/\\\\<>=|&~^:.,;!?@#$%']+\\|."

let tokens s =
  let rec go i acc = if i >= String.length s then List.rev acc else if Str.string_match token s i then go (Str.match_end ()) (Str.matched_string s :: acc) else go (i + 1) (String.make 1 s.[i] :: acc) in
  Array.of_list (go 0 [])

let is_space t = String.trim t = ""
let is_word t = t <> "" && (match t.[0] with 'a' .. 'z' | 'A' .. 'Z' | '_' -> true | _ -> false)

let damage st s =
  let l = tokens s in
  let n = Array.length l in
  if n < 5 then s
  else
    (* The first lines of a module are left alone most of the time. *)
    let any p = let rec go k = let i = rnd st n in if k = 0 || p l.(i) then i else go (k - 1) in go 50 in
    let solid t = not (is_space t) in
    let line i = let a = ref i and z = ref i in while !a > 0 && l.(!a - 1) <> "\n" do decr a done; while !z < n - 1 && l.(!z) <> "\n" do incr z done; !a, !z in
    let concat a = String.concat "" (Array.to_list a) in
    let set i t = l.(i) <- t; concat l in
    match rnd st 15 with
    | 0 | 1 -> set (any solid) ""
    | 2 -> let i = any solid in set i (l.(i) ^ " " ^ l.(i))
    | 3 -> let i = any solid and j = any solid in let t = l.(i) in l.(i) <- l.(j); l.(j) <- t; concat l
    | 4 | 5 -> set (any is_word) l.(any is_word)
    | 6 | 7 -> set (any (fun t -> solid t && not (is_word t))) l.(any (fun t -> solid t && not (is_word t)))
    | 8 -> let a, z = line (any solid) in String.concat "" (Array.to_list (Array.sub l 0 a) @ Array.to_list (Array.sub l (min n (z + 1)) (max 0 (n - z - 1))))
    | 9 -> let a, z = line (any solid) in String.concat "" (Array.to_list (Array.sub l 0 (z + 1)) @ Array.to_list (Array.sub l a (n - a)))
    | 10 -> String.sub s 0 (rnd st (String.length s))
    | 11 -> set (any solid) (l.(any solid) ^ " " ^ l.(any solid))
    | 12 -> let i = any is_space in set i (if rnd st 2 = 0 then "" else l.(i) ^ "  ")
    | 13 -> let i = rnd st (String.length s) in String.sub s 0 i ^ String.make 1 (Char.chr (if rnd st 4 = 0 then rnd st 256 else 33 + rnd st 94)) ^ String.sub s (i + 1) (String.length s - i - 1)
    | _ -> let i = any (fun t -> t <> "" && t.[0] >= '0' && t.[0] <= '9') in set i (match rnd st 4 with 0 -> "0" | 1 -> "99999999999999999999" | 2 -> "" | _ -> string_of_int (rnd st 100))

let () =
  match Array.to_list Sys.argv with
  | _ :: seed :: count :: dir :: files when files <> [] ->
      let files = Array.of_list (if files = [ "-" ] then In_channel.input_lines stdin else files) in
      let mkdir d = if not (Sys.file_exists d) then Sys.mkdir d 0o755 in
      mkdir dir;
      for i = 1 to int_of_string count do
        let st = Random.State.make [| int_of_string seed; i |] in
        let f = files.(rnd st (Array.length files)) in
        let s = ref (read f) in
        for _ = 0 to (match rnd st 6 with 0 -> 1 | 1 -> 2 | _ -> 0) do s := damage st !s done;
        let d = Filename.concat dir (string_of_int i) in
        mkdir d;
        let from = Filename.dirname f in
        Array.iter
          (fun g ->
            if (Filename.check_suffix g ".tla" || Filename.check_suffix g ".ax") && g <> Filename.basename f then begin
              let g' = Filename.concat d g and g = Filename.concat from g in
              if not (Sys.file_exists g') then Unix.symlink (if Filename.is_relative g then Filename.concat (Sys.getcwd ()) g else g) g'
            end)
          (Sys.readdir from);
        let f = Filename.concat d (Filename.basename f) in
        Out_channel.with_open_bin f (fun oc -> output_string oc !s);
        print_endline f
      done
  | _ -> prerr_endline "broken SEED COUNT DIR FILES..."; exit 2
