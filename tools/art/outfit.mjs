import {g,mirror,both,path,line,oval,dot,spark,moon,sun,F} from './paint.mjs';

export function outfit(c){
 const shoulders=path('M418 655L606 655L621 738Q664 783 791 803Q898 829 913 935L961 1166H63L111 935Q126 829 233 803Q361 779 403 738Z',F('fabric'),c.ink,7);
 const neck=path('M438 618H586L590 724Q602 766 662 793L512 910L362 793Q422 766 434 724Z',F('neck'),c.line,5)
   +path('M439 676Q511 758 585 678L588 714Q510 800 436 711Z','#d0857b','none',0,.74)
   +line('M400 788q37-15 86 9m138-9q-37-15-86 9','#b7676a',3);
 const jacket=both(path('M383 740L276 782Q111 806 97 950L53 1160H343Q304 1007 335 944L393 847Z',F('fabric'),c.ink,7)
  +path('M102 1117L136 972L156 1026Q168 924 261 855L297 933L237 1056L267 1160H100Z',c.fabric[2],'none',1,.76)
  +path('M264 842Q151 877 127 953L93 1134L118 1081L162 961L161 973Z',c.fabric[0])
  +line('M264 842Q179 875 144 934M316 1157Q295 1084 319 1019',c.ink,4)
  +path('M137 942L221 961L194 1068L99 1044Z',c.ink,c.ink,5)
  +line('M146 955L208 968L187 1054L113 1037Z',c.trim,4)
  +(c.warm?sun(159,1005,32,F('gold'),c.ink):spark(160,1004,29,c.shine))
  +line('M172 1120l40 10M164 1137l40 10',c.trim,7));
 return shoulders+jacket+neck+(c.warm?nang(c):suong(c));
}
function suong(c){
 const uniform=path('M346 795Q508 886 681 795Q747 966 696 1155H328Q277 963 346 795Z','#f0eaff',c.ink,6)
  +both(path('M389 823Q456 935 469 1153H367Q292 1070 306 945Z','#c5b5e9')
    +path('M438 866L491 931L443 992L389 854Z','#aba3d7')
    +line('M475 993Q489 1091 475 1151','#9987ca',4))
  +line('M512 949V1152',c.ink,4)
  +dot(534,1044,8,F('gold'),c.ink,2)+dot(534,1117,8,F('gold'),c.ink,2);
 const cape=both(path('M368 723L403 704Q364 814 494 911L429 1077L403 1206H261Q271 1068 305 962L203 863Z',F('fringe'),c.ink,7)
  +path('M286 902Q380 991 470 901L452 983L382 1152H325Z',c.fabric[1],c.line,4)
  +path('M396 707C322 722 153 782 124 898Q296 914 412 980L464 940Q334 843 396 707Z',F('fabric'),c.ink,7)
  +line('M382 723Q342 825 445 938L409 963Q300 906 147 884Q206 765 345 747',c.trim,8)
  +line('M365 744Q335 823 431 940L405 951Q300 895 165 874',c.metal,3)
  +spark(251,836,31,c.metal)+spark(287,811,12,c.shine)
  +dot(322,895,7,c.metal,c.ink,2)
  +line('M322 898Q370 1002 469 896',c.metal,3)
  +dot(355,940,6,'#fff6d9')+dot(400,944,5,'#fff6d9'));
 const bow=both(path('M513 886L431 840Q402 824 400 849L397 924Q400 957 432 943L512 908Z',F('trim'),c.ink,6)
  +path('M497 901Q452 874 416 876L449 893L417 917Q466 917 497 901Z',c.hair[0])
  +path('M501 921L496 1050L460 1016L426 1030L462 928Z',F('gem'),c.ink,4)
  +line('M489 933l-10 81',c.shine,3));
 return uniform+cape+bow+dot(512,901,44,F('gold'),c.ink,5)+dot(512,901,35,F('gem'),c.ink,3)
   +moon(511,899,25,c.shine,c.ink)+path('M512 951Q481 1003 512 1007Q543 1003 512 951Z',F('gold'),c.ink,4);
}
function nang(c){
 const inner=path('M326 801Q512 900 698 801L753 1134L752 1160H276L285 1010Z','#154757',c.ink,6)
  +both(path('M393 886L451 1153H334L300 1046Z','#17394a')+line('M310 921Q358 987 413 1152',c.gem,10))
  +line('M512 885V1156','#fff8da',6);
 const hood=both(path('M389 696C296 687 161 724 195 820Q216 899 254 923Q308 961 345 1159H421L449 948L503 895Z',F('fabric'),c.ink,7)
    +path('M218 790Q285 879 383 906L322 922L359 1119Q266 935 254 918Q233 881 218 790Z',c.fabric[2])
    +line('M228 759C175 877 350 869 401 1008L368 945',c.trim,6)
    +path('M379 719C295 731 281 790 305 833L412 876Z',c.hair[0],c.ink,4)
    +line('M383 958L397 1112',c.ink,5)+line('M375 966L386 1093',c.gem,3));
 const scarf=path('M376 719Q503 812 649 719Q718 727 735 801L707 861Q711 910 598 929Q438 979 334 874L304 836L324 758Z','#209283',c.ink,7)
  +path('M365 738Q503 837 662 741Q568 846 408 813Q345 801 365 738Z','#5ad0a7')
  +path('M340 839Q422 924 566 897Q487 920 437 910Q590 949 709 846L735 803Q549 890 377 813L340 812Z','#126573')
  +line('M329 780Q407 840 591 808M358 858Q464 929 688 862',c.shine,6)
  +path('M561 918L644 880Q726 930 743 1053L670 1036L625 1101Q618 964 561 918Z',F('trim'),c.ink,7)
  +line('M653 922Q696 954 712 1010M660 967L687 1023',c.shine,5);
 const strings=both(line('M372 888Q436 902 417 1075',c.ink,13)+line('M372 888Q436 902 417 1075','#fff9ca',6)
   +dot(372,888,13,c.metal,c.ink,4)+dot(372,888,5,c.ink)
   +path('M406 1044H426V1098H405Z',F('gold'),c.line,4));
 return inner+hood+scarf+strings+dot(604,898,49,'#f16c43',c.ink,6)+dot(604,898,41,'#fff2c3',c.ink,4)
   +sun(604,898,35,F('gold'),c.ink)+path('M493 968L511 945L530 968L529 1027L494 1026Z',F('gold'),c.ink,5)
   +oval(511,996,8,15,'#144554',c.ink,3);
}
