package dev.mayrelay.model;

import static dev.mayrelay.model.SafeInput.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.zip.GZIPInputStream;

/** Inspect only regular Unity tar assets. Never install scripts or extract paths. */
final class UnityModel {
    static byte[] read(InputStream source)throws IOException{
        byte[] found=null,header=new byte[512],scratch=new byte[32768];
        long remaining=384L*MIB;
        try(DataInputStream in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(source,32768)))){
            for(int i=0;i<8192;i++){
                in.readFully(header);
                if(header[0]==0){
                    require(found!=null,"no_avatar");
                    return found;
                }
                long length=0;
                for(int j=124;j<136;j++){
                    int ch=header[j];
                    if(ch==0||ch==32)continue;
                    require(ch>=48&&ch<=55,"zip_format");
                    length=length*8+ch-48;
                }
                long padded=(length+511)&~511L;
                remaining-=padded+512;
                require(remaining>=0,"complex");
                String name=new String(header,0,100,StandardCharsets.US_ASCII).split("\\x00",2)[0];
                if((header[156]==48||header[156]==0)&&name.endsWith("/asset")&&length>=23){
                    in.readFully(scratch,0,23);
                    padded-=23;
                    if(new String(scratch,0,18,StandardCharsets.US_ASCII).equals("Kaydara FBX Binary")){
                        require(found==null,"zip_many");
                        require(length<=32*MIB,"vrm_size");
                        found=new byte[(int)length];
                        System.arraycopy(scratch,0,found,0,23);
                        in.readFully(found,23,found.length-23);
                        padded-=found.length-23;
                    }
                }
                while(padded>0){
                    int n=(int)Math.min(padded,scratch.length);
                    in.readFully(scratch,0,n);padded-=n;
                }
            }
        }
        throw new Invalid("complex");
    }
}
