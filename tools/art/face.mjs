import {g,mirror,both,path,line,oval,dot,spark,moon,sun,F} from './paint.mjs';
export function skin(c){
 const ear=path('M304 493C238 437 212 475 245 543Q265 585 300 575Z',F('skin'),c.line,5)
  +path('M272 544Q218 460 283 511Q256 505 272 544','#e88d84')
  +dot(263,555,7,c.metal,c.line,3);
 const face=path('M252 371C253 201 366 133 512 133C675 133 773 226 772 372L753 493C747 582 695 643 549 709Q510 728 474 709C336 646 277 589 271 493Z',F('skin'),c.line,6);
 const shadows=both(path('M271 319Q246 516 326 600L319 535L339 465L347 312Z','#e9908c','none',0,.44)
   +oval(334,564,100,48,F('cheek'),'none',0,.68)
   +line('M301 563l9-11M316 567l9-12M330 568l9-10','#dd797e',2.5,.65)
   +dot(354,553,3,'#fff6ee'));
 return both(ear)+face+shadows;
}
export function eye(c){
 const x=388,y=485;
 const white=path('M308 464C314 416 410 401 457 466Q466 500 436 523C398 547 342 540 323 509Q314 493 308 464Z','#fffaf4');
 const sclera=path('M313 472Q383 438 455 476Q425 413 365 424Q310 430 313 472Z','#d1b4c8');
 const lashes=path('M296 420Q304 439 331 432C370 404 428 415 460 468Q440 447 420 444C368 426 318 447 323 502Q309 490 306 466L289 451Q305 454 313 450Q300 437 296 420Z',c.line,c.line,2)
 +path('M314 453Q293 446 287 435Q295 456 316 467Z',c.line)
 +path('M318 449Q311 433 315 422L327 440Z',c.line)
 +line('M316 412Q381 377 432 420','#ac5e66',4,.7)
 +path('M339 521Q385 552 434 519Q396 556 339 521Z',c.line)
 +line('M341 523l-8 4m14-1l-5 5',c.line,3)
 +dot(452,493,3.5,'#fff');
 const iris=oval(x,y-4,46,53,c.ink)
 +oval(x,y-3,42,48,F('iris'))
 +path('M350 484Q375 527 425 490Q421 519 390 528Q360 522 350 484Z',c.eye[2],'none',1,.84)
 +oval(x,y-8,23,35,c.eye[0],'none',0,.9)
 +oval(x+1,y-8,13,23,c.ink)
 +line('M358 503Q386 537 416 504',c.eye[3],5)
 +line('M358 488l7 6m45 5 8-8m-40 21 2 6m15-6-1 7',c.eye[3],2.5)
 +oval(370,457,14,11,'#fffdfa')
 +dot(385,467,5,'#fff')
 +spark(406,491,12,'#fff9d0')
 +dot(409,465,4,c.eye[3])+dot(361,496,4,'#fff');
 const closed=path(c.warm?'M303 494Q383 424 455 497Q382 451 317 508L290 499L312 497Z':'M302 478C338 520 403 518 453 484Q390 547 313 504L298 510L307 499L290 491L307 493Z',c.line)
   +line('M319 499l-5 10M330 501l-4 11',c.line,4);
 const brow=path(c.warm?'M306 383Q352 342 442 385Q362 356 306 383Z':'M307 379Q350 348 441 371Q349 362 307 379Z',c.hair[0],c.hair[0],3);
 return {white:white+sclera,iris,lashes,closed,brow};
}
export function details(c) {
 const nose=path('M508 541q-13 19 2 23l7-3-9-6Z','#d98175','none',0,.76)
   +oval(509,542,6,4,'#fffaf4')
   +(c.warm?both(dot(350,558,2.8,'#c77266')+dot(366,564,3.2,'#c77266')+dot(387,555,2.2,'#c77266')):dot(663,543,4,c.line));
 const mouth=path('M470 611Q486 620 510 616Q529 620 554 610Q536 625 510 622Q483 624 470 611Z','#993e52')+line('M501 636q11 4 22-1','#ed9989',3);
 const smile=path('M452 598Q493 630 569 597Q513 656 452 598Z','#a63d55')
   +path('M466 606Q514 622 555 606Q511 633 466 606Z','#fff7f3');
 const talk=path('M466 604Q512 610 558 604C554 655 535 666 513 666C486 666 469 645 466 604Z',F('lip'),'#8a364e',4)
   +path('M475 607Q513 613 549 607L542 621Q516 625 481 621Z','#fff7ed')
   +path('M481 645Q509 625 543 646Q512 682 481 645Z','#ff9a9c')
   +line('M496 647q9-6 19-5','#ffc5b1',4);
 const blush=both(oval(354,562,98,47,F('cheek'))+oval(338,561,18,5,'#fff8ec','none',0,.56));
 return {nose,mouth,smile,talk,blush};
}
export function earrings(c){
 const charm=dot(266,560,9,F('gold'),c.line,3)+line('M266 570v34',c.ink,5)+line('M266 570v34',c.metal,2)
  +dot(266,583,5,c.shine,c.ink,2)+(c.warm?sun(266,618,27,c.metal,c.ink):spark(266,618,24,F('gold'),c.ink,5))
  +path('M266 644q-24 31 0 35q24-4 0-35Z',F('gem'),c.ink,3);
 return both(charm);
}
