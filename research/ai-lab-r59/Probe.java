package ru.dikora.app.data.ai;
import java.security.*;
public class Probe {
 public static void main(String[] args) throws Exception {
  KeyPairGenerator gen=KeyPairGenerator.getInstance("EC");
  gen.initialize(256);
  KeyPair pair=gen.generateKeyPair();
  System.out.print(LabDevice.sign(pair.getPublic(),pair.getPrivate(),"{\"question\":\"Окунь\"}".getBytes("UTF-8")));
 }
}