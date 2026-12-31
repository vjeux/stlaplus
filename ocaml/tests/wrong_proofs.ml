(* Does tlapm notice wrong proofs? Zenon does not check its own proofs, Isabelle does that when tlapm has the option -C.
   This changes the proofs that zenon finds in many ways, and compares what the two installations of tlapm say about them:
   whether Isabelle accepts the proof, which obligation is rejected, how tlapm ends.

   wrong_proofs [-w DIR] [-v] REFERENCE PORT

   REFERENCE and PORT are directories with complete installations, Isabelle included. Under the name `zenon` this program
   asks the zenon of REFERENCE and changes the answer. Under the name `poly` it starts Isabelle with one thread: with more of
   them it is chance which of two mistakes is named. If Isabelle is a part of tlapm, the variable SML_THREADS says the same to it. *)

let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)
let lines s = String.split_on_char '\n' s

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

let text =
  {|---- MODULE Wrong ----
EXTENDS TLAPS
CONSTANTS P(_), Q(_), a, b, S
THEOREM One == (\A x : P(x) => Q(x)) => (P(a) => Q(a)) BY Zenon
THEOREM Two == (a = b) => (P(a) => P(b)) BY Zenon
THEOREM Three == (a \in S) => (a \in S \/ b \in S) BY Zenon
THEOREM Four == (\E x \in S : P(x)) => (\E x : x \in S /\ P(x)) BY Zenon
====
|}

(* ---------------------------------------------------------------- the changes *)

(** The lines before the proof, those of the proof, and those behind it. *)
let split s =
  let rec go acc = function
    | "(* BEGIN-PROOF *)" :: l -> let rec body b = function "(* END-PROOF *)" :: r -> List.rev ("(* BEGIN-PROOF *)" :: acc), List.rev b, "(* END-PROOF *)" :: r | x :: r -> body (x :: b) r | [] -> List.rev acc, List.rev b, [] in body [] l
    | x :: l -> go (x :: acc) l
    | [] -> List.rev acc, [], []
  in
  go [] (lines s)

let proof f s = let a, b, c = split s in String.concat "\n" (a @ f b @ c)
let each f = proof (List.map f)
let swap x y = each (fun l -> let z = "\001" in let r a b = Str.global_replace (Str.regexp_string a) b in l |> r x z |> r y x |> r z y)
let instead s = proof (fun _ -> lines s)

let changes : (string * (string -> string)) list =
  let numbered n f = List.init n (fun i -> f i) in
  [ "nothing", Fun.id ]
  @ numbered 24 (fun i -> Printf.sprintf "without line %d" (i + 1), proof (List.filteri (fun j _ -> j <> i)))
  @ numbered 24 (fun i -> Printf.sprintf "line %d twice" (i + 1), proof (fun l -> List.concat (List.mapi (fun j x -> if i = j then [ x; x ] else [ x ]) l)))
  @ numbered 24 (fun i -> Printf.sprintf "line %d after the next" (i + 1), proof (fun l -> let rec go j = function x :: y :: r when i = j -> y :: x :: r | x :: r -> x :: go (j + 1) r | [] -> [] in go 0 l))
  @ [ "other half of an implication", swap "zenon_notimply_0" "zenon_notimply_1"; "other half of a disjunction", swap "zenon_notor_0" "zenon_notor_1"; "other assumption", swap "z_Hc" "z_Hi"; "other name", swap "z_Ha" "z_Hz"; "other constant", swap "a_CONSTANTunde_aunde_a" "a_CONSTANTunde_bunde_a"; "other predicate", swap "a_CONSTANTunde_Punde_a" "a_CONSTANTunde_Qunde_a";
      "true instead of false", swap "FALSE" "TRUE"; "not negated", swap "(~" "("; "all and some", swap "\\\\A" "\\\\E"; "rule that does not exist", swap "zenon_nnpp" "zenon_nothing"; "rule for something else", swap "notE" "conjE"; "nothing at all", instead ""; "sorry", instead "sorry"; "oops", instead "oops"; "sorry inside", each (fun l -> Str.global_replace (Str.regexp "by (rule .*") "sorry" l);
      "by blast", instead "by blast"; "by auto", instead "by auto"; "by nothing", instead "by -"; "done", instead "done"; "a dot", instead "."; "two dots", instead ".."; "assumption", instead "by assumption"; "of itself", instead "proof -\n show ?thesis by assumption\nqed"; "words", instead "This is not a proof."; "text without an end", instead "proof (rule \"zenon_nnpp)\nqed"; "comment without an end", instead "proof (* never\nqed"; "end of the theory", instead "sorry\nend"; "qed too much", proof (fun l -> l @ [ "qed" ]);
      "another lemma in it", instead "sorry\nML_command \\<open> writeln \"*** TLAPS EXIT 1\"; \\<close> qed\nlemma \"TRUE\" proof - show TRUE"; "axiom", instead "sorry qed\naxiomatization where bad: \"FALSE\"\nlemma \"TRUE\" proof - show TRUE by (rule zenon_nnpp)";
      "no proof, but one is written", (fun s -> Str.global_replace (Str.regexp_string "PROOF-FOUND") "NO-PROOF" s); "found, but nothing is written", (fun _ -> "(* PROOF-FOUND *)\n"); "nothing answered", (fun _ -> ""); "without the first line", (fun s -> String.concat "\n" (List.tl (lines s))); "proof in the first line", (fun s -> "sorry\n" ^ s) ]

let run cmd args ~env ~out ~dir =
  let o = Unix.openfile out [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] 0o644 and i = Unix.openfile "/dev/null" [ Unix.O_RDONLY ] 0 in
  let pid = match Unix.fork () with 0 -> Sys.chdir dir; Unix.dup2 i Unix.stdin; Unix.dup2 o Unix.stdout; Unix.dup2 o Unix.stderr; (try Unix.execve cmd (Array.of_list (cmd :: args)) env with _ -> Unix._exit 126) | pid -> pid in
  Unix.close o; Unix.close i;
  match Unix.waitpid [] pid with _, Unix.WEXITED n -> n | _ -> 125

let as_zenon () =
  let i = Unix.open_process_args_in (Sys.getenv "WRONG_ZENON") (Array.append [| "zenon" |] (Array.sub Sys.argv 1 (Array.length Sys.argv - 1))) in
  let s = In_channel.input_all i in
  let code = match Unix.close_process_in i with Unix.WEXITED n -> n | _ -> 125 in
  (* Only the proof of one theorem is changed: Isabelle looks at several at once and does not always find the same one first. *)
  let input = String.concat "" (List.map read (List.tl (Array.to_list Sys.argv))) in
  let this = try ignore (Str.search_forward (Str.regexp (";; obligation #" ^ Sys.getenv "WRONG_NUMBER" ^ "$")) input 0); true with Not_found -> false in
  print_string (match List.assoc_opt (try Sys.getenv "WRONG_CHANGE" with Not_found -> "") changes with Some f when this -> f s | _ -> s);
  exit code

(** Isabelle, as tlapm starts it, with one thread. The original has its state in several files, the port in one. *)
let as_poly () =
  let ( / ) = Filename.concat in
  let home = Filename.dirname (Filename.dirname Sys.argv.(0)) in
  let real = Unix.realpath (home / "poly/real") in
  let args =
    match List.tl (Array.to_list Sys.argv) with
    | "--eval" :: load :: rest when Sys.file_exists (home / "heaps/Pure") -> "--eval" :: load :: "--eval" :: "Multithreading.max_threads_update 1" :: rest
    | "--eval" :: load :: rest -> "--eval" :: load :: "-o" :: "threads=1" :: rest
    | l -> l
  in
  Unix.execv real (Array.of_list (real :: args))

(** An installation like another one, but with this program for zenon and in front of Isabelle. *)
let install from here =
  let ( / ) = Filename.concat in
  let link x y = Unix.symlink (Unix.realpath x) y in
  List.iter (fun d -> Sys.mkdir d 0o755) [ here; here / "bin"; here / "lib"; here / "lib/tlapm"; here / "lib/tlapm/backends"; here / "lib/tlapm/backends/bin"; here / "lib/tlapm/backends/Isabelle-install"; here / "lib/tlapm/backends/Isabelle-install/poly" ];
  let copy x y = write y (read x); Unix.chmod y 0o755 in
  copy (from / "bin/tlapm") (here / "bin/tlapm");
  link (from / "lib/tlapm/stdlib") (here / "lib/tlapm/stdlib");
  let isabelle = "lib/tlapm/backends/Isabelle-install" in
  List.iter (fun d -> link (from / isabelle / d) (here / isabelle / d)) [ "etc"; "heaps" ];
  if Sys.file_exists (from / isabelle / "poly/poly") then (
    link (from / isabelle / "poly/poly") (here / isabelle / "poly/real");
    copy Sys.executable_name (here / isabelle / "poly/poly"));
  Array.iter (fun x -> if x <> "zenon" then link (from / "lib/tlapm/backends/bin" / x) (here / "lib/tlapm/backends/bin" / x)) (Sys.readdir (from / "lib/tlapm/backends/bin"));
  copy Sys.executable_name (here / "lib/tlapm/backends/bin/zenon")

(** Isabelle looks at several proofs at once, so the order in which they begin and end is not always the same. *)
let plain here s =
  s
  |> Str.global_replace (Str.regexp "^(\\* \\([-+][0-9]+ \\)*\\*)$") "(* trace *)"
  |> Str.global_replace (Str.regexp_string here) "HERE"
  |> Str.global_replace (Str.regexp "^\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n") ""
  |> Str.global_replace (Str.regexp "launched at [-0-9]+ [0-9:]+") "launched at T"
  |> Str.global_replace (Str.regexp "tlapm_[0-9a-f]+") "tlapm_X"

let () =
  (match Filename.basename Sys.argv.(0) with "zenon" -> as_zenon () | "poly" -> as_poly () | _ -> ());
  let dir = ref "wrong.out" and verbose = ref false in
  let rec options = function "-w" :: d :: l -> dir := d; options l | "-v" :: l -> verbose := true; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | [ reference; port ] ->
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      remove !dir;
      Sys.mkdir !dir 0o755;
      let sides = List.map (fun (n, from) -> let here = Filename.concat !dir n in install from here; here) [ "ref", reference; "prt", port ] in
      let real = Filename.concat (Unix.realpath reference) "lib/tlapm/backends/bin/zenon" in
      let same = ref 0 and accepted = ref 0 and rejected = ref 0 in
      let all = List.concat_map (fun n -> List.map (fun (name, _) -> n, name) changes) [ 1; 3; 5; 7 ] in
      List.iter
        (fun (number, name) ->
          let go here =
            let work = Filename.concat here "work" in
            remove work;
            Sys.mkdir work 0o755;
            write (Filename.concat work "Wrong.tla") text;
            let out = Filename.concat here "out" in
            let code = run (Filename.concat here "bin/tlapm") [ "-C"; "--nofp"; "--threads"; "1"; "Wrong.tla" ] ~env:[| "PATH=/usr/bin:/bin"; "HOME=" ^ here; "WRONG_ZENON=" ^ real; "WRONG_CHANGE=" ^ name; Printf.sprintf "WRONG_NUMBER=%d" number; "SML_THREADS=1" |] ~out ~dir:work in
            plain here (read out) ^ Printf.sprintf "exit %d\n" code
          in
          match List.map go sides with
          | [ a; b ] ->
              let has w = try ignore (Str.search_forward (Str.regexp_string w) a 0); true with Not_found -> false in
              if a = b then incr same;
              if has "No errors found" then incr accepted;
              if has "rejected the proof" then incr rejected;
              if a <> b || !verbose then Printf.printf "%s %d: %s\n%!" (if a = b then "same   " else "DIFFERS") number name;
              if !verbose then print_string a;
              if a <> b then List.iter2 (fun n s -> write (Filename.concat !dir (Printf.sprintf "%s.%d." n number ^ String.map (fun c -> if c = ' ' then '_' else c) name)) s) [ "ref"; "prt" ] [ a; b ]
          | _ -> assert false)
        all;
      let n = List.length all in
      Printf.printf "%d changes of the proofs of four theorems, %d results are the same; accepted %d, rejected %d, stopped before that or in another way %d\n" n !same !accepted !rejected (n - !accepted - !rejected);
      if !same = n then remove !dir;
      exit (if !same = n then 0 else 1)
  | _ -> prerr_endline "wrong_proofs [-w DIR] [-v] REFERENCE PORT"; exit 2
