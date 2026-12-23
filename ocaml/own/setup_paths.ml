(* Where the files of tlapm are. In the original, dune writes the directories into the program when it is installed; the
   lists are empty before that, and tlapm looks beside itself, in ../lib/tlapm. The same holds here. The variable
   DUNE_DIR_LOCATIONS, which [dune exec] sets, names directories in the form PACKAGE:SECTION:DIRECTORY:... *)

let sections = [ "lib"; "lib_root"; "libexec"; "libexec_root"; "bin"; "sbin"; "toplevel"; "share"; "share_root"; "etc"; "doc"; "stublibs"; "man"; "misc" ]

let dirs =
  match Sys.getenv_opt "DUNE_DIR_LOCATIONS" with
  | None -> []
  | Some s ->
      let rec decode = function
        | [] -> []
        | package :: section :: dir :: l ->
            if not (List.mem section sections) then invalid_arg ("Dune-site: Unknown section " ^ section);
            (package, section, dir) :: decode l
        | _ -> invalid_arg (Printf.sprintf "Invalid value DUNE_DIR_LOCATIONS=%S" s)
      in
      decode (String.split_on_char ':' s)

let site section suffix =
  List.filter_map (fun (p, s, dir) -> if p = "tlapm" && s = section then Some (Filename.concat dir suffix) else None) dirs

module Sites = struct
  let backends : string list = site "libexec" "backends"
  let stdlib : string list = site "lib" "stdlib"
end
